package engine.state.memory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import engine.execution.Retryability;
import engine.execution.TaskFailure;
import engine.execution.TaskFailurePhase;
import engine.execution.TaskFailureType;
import engine.support.MutableClock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.CompiledTask;
import engine.compilation.CompiledTaskInput;
import engine.compilation.CompiledWorkflow;
import engine.compilation.value.ObjectValue;
import engine.hash.CompiledWorkflowHasher;
import engine.policy.RetryPolicy;
import engine.state.*;
import engine.task.TaskType;

class InMemoryExecutionStateManagerTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final Clock clock = Clock.fixed(currentTime, ZoneOffset.UTC);
    private final MutableClock mutableClock = new MutableClock(currentTime, ZoneOffset.UTC);

    @Test
    void createsWorkflowRunWithPendingTasks() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        CompiledWorkflow workflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", workflow);

        Optional<WorkflowRunSnapshot> optionalWorkflowRun = stateManager.tryCreateWorkflowRun("workflow-run-1", compiledWorkflow.getCompiledWorkflowId());

        assertTrue(optionalWorkflowRun.isPresent());

        WorkflowRunSnapshot workflowRun = optionalWorkflowRun.get();
        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals("workflow-run-1", workflowRun.getWorkflowRunId());
        assertEquals(WorkflowRunStatus.CREATED, workflowRun.getWorkflowRunStatus());
        assertEquals(currentTime, workflowRun.getCreationTime());
        assertNull(workflowRun.getStartTime());
        assertNull(workflowRun.getCompletionTime());

        assertEquals("task-1", taskRun.getTaskId());
        assertEquals(TaskRunStatus.PENDING, taskRun.getTaskRunStatus());
        assertEquals(0, taskRun.getAttemptCount());
        assertEquals("workflow-run-1:task-1", taskRun.getIdempotencyKey());
    }

    @Test
    void doesNotCreateWorkflowRunTwice() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        CompiledWorkflow workflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", workflow);

        Optional<WorkflowRunSnapshot> firstOptionalWorkflowRun = stateManager.tryCreateWorkflowRun("workflow-run-1", compiledWorkflow.getCompiledWorkflowId());
        Optional<WorkflowRunSnapshot> secondOptionalWorkflowRun = stateManager.tryCreateWorkflowRun("workflow-run-1", compiledWorkflow.getCompiledWorkflowId());

        assertTrue(firstOptionalWorkflowRun.isPresent());
        assertTrue(secondOptionalWorkflowRun.isEmpty());
    }

    @Test
    void startsWorkflowAndMarksRootTaskReady() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);
        TaskRunSnapshot taskRunBeforeStart = stateManager.getTaskRun("workflow-run-1", "task-1");

        Optional<WorkflowRunSnapshot> optionalStartedWorkflowRun = stateManager.tryStartWorkflowRun("workflow-run-1", Set.of("task-1"), currentTime, workflowRun.getVersion());

        assertTrue(optionalStartedWorkflowRun.isPresent());

        WorkflowRunSnapshot startedWorkflowRun = optionalStartedWorkflowRun.get();
        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals(WorkflowRunStatus.RUNNING, startedWorkflowRun.getWorkflowRunStatus());
        assertEquals(currentTime, startedWorkflowRun.getStartTime());
        assertEquals(TaskRunStatus.READY, taskRun.getTaskRunStatus());
        assertEquals(currentTime, taskRun.getReadyTime());
        assertTrue(taskRun.getVersion() > taskRunBeforeStart.getVersion());
    }

    @Test
    void doesNotStartWorkflowWithStaleVersion() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);

        Optional<WorkflowRunSnapshot> optionalStartedWorkflowRun = stateManager.tryStartWorkflowRun("workflow-run-1", Set.of("task-1"), currentTime, workflowRun.getVersion() + 1);

        assertTrue(optionalStartedWorkflowRun.isEmpty());

        WorkflowRunSnapshot unchangedWorkflow = stateManager.getWorkflowRun("workflow-run-1");
        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals(WorkflowRunStatus.CREATED, unchangedWorkflow.getWorkflowRunStatus());
        assertEquals(TaskRunStatus.PENDING, taskRun.getTaskRunStatus());
    }

    @Test
    void claimsReadyTask() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        startWorkflow(stateManager);

        TaskRunSnapshot readyTask = stateManager.getTaskRun("workflow-run-1", "task-1");

        Instant leaseExpirationTime = currentTime.plusSeconds(30);

        Optional<TaskAttemptSnapshotResult> optionalClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-1", leaseExpirationTime, readyTask.getVersion()));

        assertTrue(optionalClaimResult.isPresent());

        TaskAttemptSnapshotResult claimResult = optionalClaimResult.get();
        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(1, taskRun.getAttemptCount());
        assertEquals(currentTime, taskRun.getStartTime());

        assertEquals("workflow-run-1", taskAttempt.getWorkflowRunId());
        assertEquals("task-1", taskAttempt.getTaskId());
        assertEquals("worker-1", taskAttempt.getWorkerId());
        assertEquals(1, taskAttempt.getAttemptNumber());
        assertEquals(TaskAttemptStatus.RUNNING, taskAttempt.getTaskAttemptStatus());
        assertEquals(currentTime, taskAttempt.getStartTime());
        assertEquals(leaseExpirationTime, taskAttempt.getLeaseExpirationTime());
    }

    @Test
    void onlyClaimsReadyTaskOnce() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        startWorkflow(stateManager);

        TaskRunSnapshot readyTask = stateManager.getTaskRun("workflow-run-1", "task-1");

        TaskClaimRequest firstRequest = new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), readyTask.getVersion());
        TaskClaimRequest secondRequest = new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-2", currentTime.plusSeconds(30), readyTask.getVersion());

        Optional<TaskAttemptSnapshotResult> firstClaimResult = stateManager.tryClaimTask(firstRequest);
        Optional<TaskAttemptSnapshotResult> secondClaimResult = stateManager.tryClaimTask(secondRequest);

        assertTrue(firstClaimResult.isPresent());
        assertTrue(secondClaimResult.isEmpty());

        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");
        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("workflow-run-1", "task-1");

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(1, taskRun.getAttemptCount());
        assertEquals(1, taskAttempts.size());
        assertEquals("worker-1", taskAttempts.get(0).getWorkerId());
    }

    @Test
    void claimedTaskIsNoLongerInReadyIndex() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        startWorkflow(stateManager);

        TaskRunSnapshot readyTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        Optional<TaskRunSnapshot> nextReadyTaskRun = stateManager.findNextReadyTask("workflow-run-1");

        assertTrue(nextReadyTaskRun.isEmpty());
    }

    @Test
    void renewsAttemptLease() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskAttemptSnapshot> optionalRenewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion());

        assertTrue(optionalRenewedTaskAttempt.isPresent());

        TaskAttemptSnapshot renewedTaskAttempt = optionalRenewedTaskAttempt.get();

        assertEquals(currentTime.plusSeconds(60), renewedTaskAttempt.getLeaseExpirationTime());
        assertTrue(renewedTaskAttempt.getVersion() > taskAttempt.getVersion());
        assertEquals(TaskAttemptStatus.RUNNING, renewedTaskAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotRenewAttemptLeaseForWrongWorker() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskAttemptSnapshot> optionalRenewedAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-2", Duration.ofSeconds(60), taskAttempt.getVersion());

        assertTrue(optionalRenewedAttempt.isEmpty());

        TaskAttemptSnapshot unchangedTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals("worker-1", unchangedTaskAttempt.getWorkerId());
        assertEquals(taskAttempt.getLeaseExpirationTime(), unchangedTaskAttempt.getLeaseExpirationTime());
        assertEquals(taskAttempt.getVersion(), unchangedTaskAttempt.getVersion());
    }

    @Test
    void recordsResolvedInput() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot attempt = claimResult.getTaskAttemptSnapshot();

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        Optional<TaskAttemptSnapshotResult> optionalRecordResolvedInputResult = stateManager.tryRecordResolvedInput("workflow-run-1", "task-1", attempt.getAttemptId(), resolvedInput, taskRun.getVersion(), attempt.getVersion());

        assertTrue(optionalRecordResolvedInputResult.isPresent());

        TaskAttemptSnapshotResult recordResolvedInputResult = optionalRecordResolvedInputResult.get();

        TaskRunSnapshot resolvedInputTaskRun = recordResolvedInputResult.getTaskRunSnapshot();

        assertEquals(resolvedInput, resolvedInputTaskRun.getResolvedInput());
    }

    @Test
    void rejectsDifferentResolvedInputOnRetry() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Map<String, Object> firstResolvedInput = Map.of("exampleInput", "example text 1");

        TaskAttemptSnapshotResult recordedInputResult = stateManager.tryRecordResolvedInput("workflow-run-1", "task-1", taskAttempt.getAttemptId(), firstResolvedInput, taskRun.getVersion(), taskAttempt.getVersion()).orElseThrow();

        Map<String, Object> secondResolvedInput = Map.of("exampleInput", "example text 2");

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> stateManager.tryRecordResolvedInput("workflow-run-1", "task-1", taskAttempt.getAttemptId(), secondResolvedInput, recordedInputResult.getTaskRunSnapshot().getVersion(), recordedInputResult.getTaskAttemptSnapshot().getVersion()));

        assertTrue(exception.getMessage().contains("Retry attempt resolved input differs from the original resolved input"));
    }

    @Test
    void doesNotClaimTaskWithStaleVersion() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        startWorkflow(stateManager);

        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        Optional<TaskAttemptSnapshotResult> optionalClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), taskRun.getVersion() + 1));

        assertTrue(optionalClaimResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals(TaskRunStatus.READY, unchangedTaskRun.getTaskRunStatus());
        assertEquals(0, unchangedTaskRun.getAttemptCount());
        assertTrue(stateManager.getTaskAttempts("workflow-run-1", "task-1").isEmpty());
    }

    @Test
    void marksAttemptSucceeded() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Map<String, Object> output = Map.of("exampleOutput", "example text");

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-1", output, currentTime.plusSeconds(5), taskRun.getVersion(), taskAttempt.getVersion());

        assertTrue(optionalSucceededResult.isPresent());

        TaskRunSnapshot succeededTaskRun = optionalSucceededResult.get();
        TaskAttemptSnapshot succeededTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.SUCCEEDED, succeededTaskRun.getTaskRunStatus());
        assertEquals(output, succeededTaskAttempt.getOutput());

        assertEquals(TaskAttemptStatus.SUCCEEDED, succeededTaskAttempt.getTaskAttemptStatus());
        assertEquals(output, succeededTaskAttempt.getOutput());
        assertEquals(currentTime.plusSeconds(5), succeededTaskAttempt.getCompletionTime());
        assertNull(succeededTaskAttempt.getLeaseExpirationTime());
    }

    @Test
    void doesNotMarkAttemptSucceededForWrongWorker() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-2", Map.of("exampleOutput", "example text"), currentTime.plusSeconds(5), taskRun.getVersion(), taskAttempt.getVersion());

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");
        TaskAttemptSnapshot unchangedTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedTaskAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotMarkAttemptSucceededWithStaleVersion() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-1", Map.of("exampleOutput", "example text"), currentTime.plusSeconds(5), taskRun.getVersion(), taskAttempt.getVersion() + 1);

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
    }

    @Test
    void findsExpiredAttempt() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        assertTrue(stateManager.findNextExpiredAttempt("workflow-run-1").isEmpty());

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("workflow-run-1");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        ExpiredAttemptResult expiredAttemptResult = optionalExpiredAttemptResult.get();

        assertEquals("task-1", expiredAttemptResult.getTaskAttemptSnapshot().getTaskId());
        assertEquals(taskAttempt.getAttemptId(), expiredAttemptResult.getTaskAttemptSnapshot().getAttemptId());
    }

    @Test
    void doesNotPromoteRetryBeforeNextAttemptTime() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        Instant nextAttemptTime = retryTaskRun.getNextAttemptTime();

        mutableClock.setInstant(nextAttemptTime.minusMillis(1));

        Optional<TaskRunSnapshot> optionalRetryPromotionTaskRun = stateManager.tryPromoteNextEligibleRetry("workflow-run-1", mutableClock.instant());

        assertTrue(optionalRetryPromotionTaskRun.isEmpty());

        TaskRunSnapshot finalTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        assertEquals(TaskRunStatus.RETRY_WAIT, finalTaskRun.getTaskRunStatus());
        assertEquals(nextAttemptTime, finalTaskRun.getNextAttemptTime());
    }

    @Test
    void promotesRetryAtNextAttemptTime() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        mutableClock.setInstant(retryTaskRun.getNextAttemptTime());

        Optional<TaskRunSnapshot> optionalRetryPromotionTaskRun = stateManager.tryPromoteNextEligibleRetry("workflow-run-1", mutableClock.instant());

        assertTrue(optionalRetryPromotionTaskRun.isPresent());

        TaskRunSnapshot retryPromotionTaskRun = optionalRetryPromotionTaskRun.get();

        assertEquals(TaskRunStatus.READY, retryPromotionTaskRun.getTaskRunStatus());
        assertEquals(mutableClock.instant(), retryPromotionTaskRun.getReadyTime());
        assertNull(retryPromotionTaskRun.getNextAttemptTime());
    }

    @Test
    void claimsSecondAttemptAfterRetry() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        mutableClock.setInstant(retryTaskRun.getNextAttemptTime());

        TaskRunSnapshot readyTaskRun = stateManager.tryPromoteNextEligibleRetry("workflow-run-1", mutableClock.instant()).orElseThrow();

        TaskAttemptSnapshotResult secondClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", mutableClock.instant(), "worker-2", mutableClock.instant().plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        TaskRunSnapshot taskRun = secondClaimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = secondClaimResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(2, taskRun.getAttemptCount());

        assertEquals(2, taskAttempt.getAttemptNumber());
        assertEquals("worker-2", taskAttempt.getWorkerId());

        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("workflow-run-1", "task-1");

        assertEquals(2, taskAttempts.size());
        assertEquals(1, taskAttempts.get(0).getAttemptNumber());
        assertEquals(2, taskAttempts.get(1).getAttemptNumber());
    }

    @Test
    void doesNotFindAttemptBeforeLeaseExpires() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime().minusMillis(1));

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("workflow-run-1");

        assertTrue(optionalExpiredAttemptResult.isEmpty());
    }

    @Test
    void findsAttemptWhenLeaseExpires() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("workflow-run-1");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        ExpiredAttemptResult expiredAttemptResult = optionalExpiredAttemptResult.get();

        assertEquals(taskAttempt.getAttemptId(), expiredAttemptResult.getTaskAttemptSnapshot().getAttemptId());
        assertEquals("task-1", expiredAttemptResult.getTaskRunSnapshot().getTaskId());
    }

    @Test
    void renewedAttemptDoesNotExpireAtOldExpirationTime() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Instant originalExpirationTime = taskAttempt.getLeaseExpirationTime();

        TaskAttemptSnapshot renewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion()).orElseThrow();

        assertTrue(renewedTaskAttempt.getLeaseExpirationTime().isAfter(originalExpirationTime));

        mutableClock.setInstant(originalExpirationTime);

        assertTrue(stateManager.findNextExpiredAttempt("workflow-run-1").isEmpty());
    }

    @Test
    void renewedAttemptExpiresAtNewExpirationTime() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        TaskAttemptSnapshot renewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion()).orElseThrow();

        mutableClock.setInstant(renewedTaskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("workflow-run-1");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        assertEquals(taskAttempt.getAttemptId(), optionalExpiredAttemptResult.get().getTaskAttemptSnapshot().getAttemptId());
    }

    @Test
    void doesNotMarkAttemptSucceededAfterLeaseExpires() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-1", Map.of("exampleOutput", "example text"), clock.instant(), taskRun.getVersion(), taskAttempt.getVersion());

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");
        TaskAttemptSnapshot unchangedAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotRenewAttemptAtLeaseExpirationTime() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<TaskAttemptSnapshot> optionalRenewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion());

        assertTrue(optionalRenewedTaskAttempt.isEmpty());
    }

    @Test
    void recoversExpiredAttemptForRetry() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("workflow-run-1").orElseThrow();

        Instant completionTime = mutableClock.instant();
        Instant nextAttemptTime = completionTime.plusSeconds(10);

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), completionTime, nextAttemptTime, expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptRetryRecoveryResult.isPresent());

        TaskAttemptSnapshotResult attemptRetryRecoveryResult = optionalAttemptRetryRecoveryResult.get();
        TaskRunSnapshot recoveredTaskRun = attemptRetryRecoveryResult.getTaskRunSnapshot();
        TaskAttemptSnapshot recoveredTaskAttempt = attemptRetryRecoveryResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RETRY_WAIT, recoveredTaskRun.getTaskRunStatus());
        assertEquals(nextAttemptTime, recoveredTaskRun.getNextAttemptTime());

        assertEquals(TaskAttemptStatus.ABANDONED, recoveredTaskAttempt.getTaskAttemptStatus());
        assertEquals(completionTime, recoveredTaskAttempt.getCompletionTime());
        assertNull(recoveredTaskAttempt.getLeaseExpirationTime());
    }

    @Test
    void claimsNewAttemptAfterExpiredAttemptRecovery() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult firstClaim = claimTask(stateManager);

        TaskAttemptSnapshot firstTaskAttempt = firstClaim.getTaskAttemptSnapshot();

        mutableClock.setInstant(firstTaskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("workflow-run-1").orElseThrow();

        Instant nextAttemptTime = mutableClock.instant().plusSeconds(10);

        TaskAttemptSnapshotResult attemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(firstTaskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), nextAttemptTime, expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion()).orElseThrow();

        mutableClock.setInstant(nextAttemptTime);

        TaskRunSnapshot readyTaskRun = stateManager.tryPromoteNextEligibleRetry("workflow-run-1", mutableClock.instant()).orElseThrow();

        TaskAttemptSnapshotResult secondClaim = stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", mutableClock.instant(), "worker-2", mutableClock.instant().plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        assertEquals(2, secondClaim.getTaskRunSnapshot().getAttemptCount());
        assertEquals(2, secondClaim.getTaskAttemptSnapshot().getAttemptNumber());

        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("workflow-run-1", "task-1");

        assertEquals(2, taskAttempts.size());
        assertEquals(TaskAttemptStatus.ABANDONED, taskAttempts.get(0).getTaskAttemptStatus());
        assertEquals(TaskAttemptStatus.RUNNING, taskAttempts.get(1).getTaskAttemptStatus());
    }

    @Test
    void recoversExpiredAttemptForPermanentFailure() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("workflow-run-1").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptFailureRecoveryResult = stateManager.tryRecoverExpiredAttemptForPermanentFailure(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptFailureRecoveryResult.isPresent());

        TaskAttemptSnapshotResult attemptFailureRecoveryResult = optionalAttemptFailureRecoveryResult.get();

        assertEquals(TaskRunStatus.FAILED, attemptFailureRecoveryResult.getTaskRunSnapshot().getTaskRunStatus());
        assertEquals(TaskAttemptStatus.ABANDONED, attemptFailureRecoveryResult.getTaskAttemptSnapshot().getTaskAttemptStatus());

        assertEquals(mutableClock.instant(), attemptFailureRecoveryResult.getTaskAttemptSnapshot().getCompletionTime());

        assertNull(attemptFailureRecoveryResult.getTaskAttemptSnapshot().getLeaseExpirationTime());
    }

    @Test
    void doesNotRecoverExpiredAttemptWithStaleTaskAttemptVersion() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("workflow-run-1").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), mutableClock.instant().plusSeconds(10), expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion() + 1);

        assertTrue(optionalAttemptRetryRecoveryResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("workflow-run-1", "task-1");
        TaskAttemptSnapshot unchangedTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedTaskAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotRecoverExpiredAttemptWithStaleTaskRunVersion() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("workflow-run-1").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), mutableClock.instant().plusSeconds(10), expiredAttempt.getTaskRunSnapshot().getVersion() + 1, expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptRetryRecoveryResult.isEmpty());
    }

    @Test
    void findsSuccessfulTaskPendingSuccessorProcessing() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> optionalSuccessorProcessingResult = stateManager.findNextPendingSuccessorProcessing("workflow-run-1");

        assertTrue(optionalSuccessorProcessingResult.isPresent());

        TaskRunSnapshot taskRun = optionalSuccessorProcessingResult.get();

        assertEquals(succeededTaskRun.getTaskId(), taskRun.getTaskId());
    }

    @Test
    void claimsSuccessorProcessing() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> optionalSuccessorProcessingClaimTaskRun = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingClaimTaskRun.isPresent());

        TaskRunSnapshot successorProcessingClaimTaskRun = optionalSuccessorProcessingClaimTaskRun.get();

        assertEquals(SuccessorProcessingStatus.PROCESSING, successorProcessingClaimTaskRun.getSuccessorProcessingStatus());

        assertEquals("scheduler-1", successorProcessingClaimTaskRun.getSchedulerId());
    }

    @Test
    void onlyClaimsSuccessorProcessingOnce() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> firstSuccessorProcessingClaimResult = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        Optional<TaskRunSnapshot> secondSuccessorProcessingClaimResult = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-2", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        assertTrue(firstSuccessorProcessingClaimResult.isPresent());
        assertTrue(secondSuccessorProcessingClaimResult.isEmpty());
    }

    @Test
    void completesSuccessorProcessing() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        TaskRunSnapshot claimedSuccessorProcessingTaskRun = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion()).orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingResult = stateManager.tryCompleteSuccessorProcessing("workflow-run-1", "task-1", claimedSuccessorProcessingTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingResult.isPresent());

        assertTrue(stateManager.findNextPendingSuccessorProcessing("workflow-run-1").isEmpty());
    }

    @Test
    void recoversExpiredSuccessorProcessing() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Instant leaseExpirationTime = mutableClock.instant().plusSeconds(30);

        TaskRunSnapshot claimedSuccessorProcessingTaskRun = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", mutableClock.instant(), leaseExpirationTime, succeededTaskRun.getVersion()).orElseThrow();

        mutableClock.setInstant(leaseExpirationTime);

        TaskRunSnapshot expiredSuccessorProcessingTaskRun = stateManager.findNextExpiredSuccessorProcessing("workflow-run-1").orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingRecoveryTaskRun = stateManager.tryRecoverSuccessorProcessing("workflow-run-1", "task-1", expiredSuccessorProcessingTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingRecoveryTaskRun.isPresent());

        Optional<TaskRunSnapshot> optionalPendingSuccessorProcessingTaskRun = stateManager.findNextPendingSuccessorProcessing("workflow-run-1");

        assertTrue(optionalPendingSuccessorProcessingTaskRun.isPresent());
        assertEquals("task-1", optionalPendingSuccessorProcessingTaskRun.get().getTaskId());
    }

    @Test
    void claimsSuccessorProcessingAfterRecovery() {
        InMemoryExecutionStateManager stateManager = createStateManager();

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Instant leaseExpirationTime = mutableClock.instant().plusSeconds(30);

        stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", mutableClock.instant(), leaseExpirationTime, succeededTaskRun.getVersion()).orElseThrow();

        mutableClock.setInstant(leaseExpirationTime);

        TaskRunSnapshot expiredSuccessorProcessingTaskRun = stateManager.findNextExpiredSuccessorProcessing("workflow-run-1").orElseThrow();

        TaskRunSnapshot successorProcessingRecoveryTaskRun = stateManager.tryRecoverSuccessorProcessing("workflow-run-1", "task-1", expiredSuccessorProcessingTaskRun.getVersion()).orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingClaim = stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-2", mutableClock.instant(), mutableClock.instant().plusSeconds(30), successorProcessingRecoveryTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingClaim.isPresent());
    }

    private InMemoryExecutionStateManager createStateManager() {
        return new InMemoryExecutionStateManager(mutableClock, new CompiledWorkflowHasher());
    }

    private WorkflowRunSnapshot createWorkflowRun(InMemoryExecutionStateManager stateManager) {
        CompiledWorkflow compiledWorkflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot storedCompiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", compiledWorkflow);

        return stateManager.tryCreateWorkflowRun("workflow-run-1", storedCompiledWorkflow.getCompiledWorkflowId()).orElseThrow();
    }

    private WorkflowRunSnapshot startWorkflow(InMemoryExecutionStateManager stateManager) {
        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);

        return stateManager.tryStartWorkflowRun("workflow-run-1", Set.of("task-1"), currentTime, workflowRun.getVersion()).orElseThrow();
    }

    private TaskAttemptSnapshotResult claimTask(InMemoryExecutionStateManager stateManager) {
        startWorkflow(stateManager);

        TaskRunSnapshot taskRun = stateManager.getTaskRun("workflow-run-1", "task-1");

        return stateManager.tryClaimTask(new TaskClaimRequest("workflow-run-1", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), taskRun.getVersion())).orElseThrow();
    }

    private CompiledWorkflow createSingleTaskWorkflow() {
        CompiledTask task = new CompiledTask("task-1", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none());

        return new CompiledWorkflow(
                "workflow-1",
                Map.of("task-1", task),
                Set.of(),
                Map.of("task-1", Set.of()),
                Map.of("task-1", Set.of()),
                Set.of("task-1"),
                List.of("task-1")
        );
    }

    private TaskRunSnapshot putTaskInRetryWait(InMemoryExecutionStateManager stateManager) {
        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Instant completionTime = currentTime.plusSeconds(5);
        Instant nextAttemptTime = currentTime.plusSeconds(15);

        return stateManager.tryMarkAttemptWaitingForRetry(taskAttempt.getAttemptId(), "worker-1", createRetryableFailure(), completionTime, nextAttemptTime, taskRun.getVersion(), taskAttempt.getVersion()).orElseThrow();
    }

    private TaskFailure createRetryableFailure() {
        return new TaskFailure(
                TaskFailureType.TASK,
                TaskFailurePhase.TASK_EXECUTION,
                Retryability.RETRYABLE,
                "EXAMPLE_FAILURE",
                "Example failure",
                RuntimeException.class.getName(),
                null
        );
    }

    private TaskFailure createLeaseRecoveryFailure() {
        return new TaskFailure(
                TaskFailureType.ENGINE,
                TaskFailurePhase.LEASE_RECOVERY,
                Retryability.RETRYABLE,
                "EXPIRED_ATTEMPT_LEASE_FAILURE",
                "Attempt lease expired",
                null,
                null
        );
    }

    private TaskRunSnapshot succeedTask(InMemoryExecutionStateManager stateManager) {
        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        return stateManager.tryMarkAttemptSucceeded(
                taskAttempt.getAttemptId(),
                "worker-1",
                Map.of("exampleOutput", "example text"),
                mutableClock.instant(),
                taskRun.getVersion(),
                taskAttempt.getVersion()
        ).orElseThrow();
    }
}