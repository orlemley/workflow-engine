package workflow.engine.state;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;

import workflow.engine.execution.Retryability;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskFailurePhase;
import workflow.engine.execution.TaskFailureType;
import workflow.engine.support.MutableClock;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.task.TaskType;

public abstract class ExecutionStateManagerTest {
    protected final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    protected final MutableClock mutableClock = new MutableClock(currentTime, ZoneOffset.UTC);

    @Test
    void createsWorkflowRunWithPendingTasks() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        CompiledWorkflow workflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", null, workflow);

        Optional<WorkflowRunSnapshot> optionalWorkflowRun = stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3));

        assertTrue(optionalWorkflowRun.isPresent());

        WorkflowRunSnapshot workflowRun = optionalWorkflowRun.get();
        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals("368a79fc-23bf-4819-96af-f74590ebee7e", workflowRun.getWorkflowRunId());
        assertEquals(WorkflowRunStatus.CREATED, workflowRun.getWorkflowRunStatus());
        assertEquals(currentTime, workflowRun.getCreationTime());
        assertNull(workflowRun.getStartTime());
        assertNull(workflowRun.getCompletionTime());

        assertEquals("task-1", taskRun.getTaskId());
        assertEquals(TaskRunStatus.PENDING, taskRun.getTaskRunStatus());
        assertEquals(0, taskRun.getAttemptCount());
        assertEquals(0, taskRun.getFailedExecutionCount());
        assertEquals(0, taskRun.getLeaseRecoveryCount());
        assertEquals("368a79fc-23bf-4819-96af-f74590ebee7e:task-1", taskRun.getIdempotencyKey());
    }

    @Test
    void doesNotCreateWorkflowRunTwice() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        CompiledWorkflow workflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", null, workflow);

        Optional<WorkflowRunSnapshot> firstOptionalWorkflowRun = stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3));
        Optional<WorkflowRunSnapshot> secondOptionalWorkflowRun = stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3));

        assertTrue(firstOptionalWorkflowRun.isPresent());
        assertTrue(secondOptionalWorkflowRun.isEmpty());
    }

    @Test
    void startsWorkflowWithoutInitializingRootTask() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);

        TaskRunSnapshot taskRunBeforeWorkflowStart = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        Optional<WorkflowRunSnapshot> optionalStartedWorkflowRun = stateManager.tryStartWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", currentTime, workflowRun.getVersion());

        assertTrue(optionalStartedWorkflowRun.isPresent());

        WorkflowRunSnapshot startedWorkflowRun = optionalStartedWorkflowRun.get();

        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(WorkflowRunStatus.RUNNING, startedWorkflowRun.getWorkflowRunStatus());
        assertEquals(currentTime, startedWorkflowRun.getStartTime());
        assertEquals(TaskRunStatus.PENDING, taskRun.getTaskRunStatus());
        assertNull(taskRun.getReadyTime());
        assertEquals(taskRunBeforeWorkflowStart.getVersion(), taskRun.getVersion());
    }

    @Test
    void doesNotStartWorkflowWithStaleVersion() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);

        Optional<WorkflowRunSnapshot> optionalStartedWorkflowRun = stateManager.tryStartWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", currentTime, workflowRun.getVersion() + 1);

        assertTrue(optionalStartedWorkflowRun.isEmpty());

        WorkflowRunSnapshot unchangedWorkflow = stateManager.getWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e");
        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(WorkflowRunStatus.CREATED, unchangedWorkflow.getWorkflowRunStatus());
        assertEquals(TaskRunStatus.PENDING, taskRun.getTaskRunStatus());
    }

    @Test
    void claimsReadyTask() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot readyTask = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        Instant leaseExpirationTime = currentTime.plusSeconds(30);

        Optional<TaskAttemptSnapshotResult> optionalClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-1", leaseExpirationTime, readyTask.getVersion()));

        assertTrue(optionalClaimResult.isPresent());

        TaskAttemptSnapshotResult claimResult = optionalClaimResult.get();
        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(1, taskRun.getAttemptCount());
        assertEquals(currentTime, taskRun.getStartTime());

        assertEquals("368a79fc-23bf-4819-96af-f74590ebee7e", taskAttempt.getWorkflowRunId());
        assertEquals("task-1", taskAttempt.getTaskId());
        assertEquals("worker-1", taskAttempt.getWorkerId());
        assertEquals(1, taskAttempt.getAttemptNumber());
        assertEquals(TaskAttemptStatus.RUNNING, taskAttempt.getTaskAttemptStatus());
        assertEquals(currentTime, taskAttempt.getStartTime());
        assertEquals(leaseExpirationTime, taskAttempt.getLeaseExpirationTime());
    }

    @Test
    void onlyClaimsReadyTaskOnce() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot readyTask = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        TaskClaimRequest firstRequest = new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), readyTask.getVersion());
        TaskClaimRequest secondRequest = new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-2", currentTime.plusSeconds(30), readyTask.getVersion());

        Optional<TaskAttemptSnapshotResult> firstClaimResult = stateManager.tryClaimTask(firstRequest);
        Optional<TaskAttemptSnapshotResult> secondClaimResult = stateManager.tryClaimTask(secondRequest);

        assertTrue(firstClaimResult.isPresent());
        assertTrue(secondClaimResult.isEmpty());

        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");
        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(1, taskRun.getAttemptCount());
        assertEquals(1, taskAttempts.size());
        assertEquals("worker-1", taskAttempts.get(0).getWorkerId());
    }

    @Test
    void claimedTaskIsNoLongerInReadyIndex() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot readyTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        Optional<TaskRunSnapshot> nextReadyTaskRun = stateManager.findNextReadyTask("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(nextReadyTaskRun.isEmpty());
    }

    @Test
    void renewsAttemptLease() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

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
        ExecutionStateManager stateManager = createStateManager(mutableClock);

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
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot attempt = claimResult.getTaskAttemptSnapshot();

        Map<String, Object> resolvedInput = Map.of("exampleInput", "example text");

        Optional<TaskAttemptSnapshotResult> optionalRecordResolvedInputResult = stateManager.tryRecordResolvedInput("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", attempt.getAttemptId(), resolvedInput, taskRun.getVersion(), attempt.getVersion());

        assertTrue(optionalRecordResolvedInputResult.isPresent());

        TaskAttemptSnapshotResult recordResolvedInputResult = optionalRecordResolvedInputResult.get();

        TaskRunSnapshot resolvedInputTaskRun = recordResolvedInputResult.getTaskRunSnapshot();

        assertEquals(resolvedInput, resolvedInputTaskRun.getResolvedInput());
    }

    @Test
    void rejectsDifferentResolvedInputOnRetry() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Map<String, Object> firstResolvedInput = Map.of("exampleInput", "example text 1");

        TaskAttemptSnapshotResult recordedInputResult = stateManager.tryRecordResolvedInput("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", taskAttempt.getAttemptId(), firstResolvedInput, taskRun.getVersion(), taskAttempt.getVersion()).orElseThrow();

        Map<String, Object> secondResolvedInput = Map.of("exampleInput", "example text 2");

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> stateManager.tryRecordResolvedInput("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", taskAttempt.getAttemptId(), secondResolvedInput, recordedInputResult.getTaskRunSnapshot().getVersion(), recordedInputResult.getTaskAttemptSnapshot().getVersion()));

        assertTrue(exception.getMessage().contains("Retry attempt resolved input differs from the original resolved input"));
    }

    @Test
    void doesNotClaimTaskWithStaleVersion() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        Optional<TaskAttemptSnapshotResult> optionalClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), taskRun.getVersion() + 1));

        assertTrue(optionalClaimResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(TaskRunStatus.READY, unchangedTaskRun.getTaskRunStatus());
        assertEquals(0, unchangedTaskRun.getAttemptCount());
        assertTrue(stateManager.getTaskAttempts("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1").isEmpty());
    }

    @Test
    void marksAttemptSucceeded() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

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
        assertEquals(0, succeededTaskRun.getFailedExecutionCount());
        assertEquals(0, succeededTaskRun.getLeaseRecoveryCount());

        assertEquals(TaskAttemptStatus.SUCCEEDED, succeededTaskAttempt.getTaskAttemptStatus());
        assertEquals(output, succeededTaskAttempt.getOutput());
        assertEquals(currentTime.plusSeconds(5), succeededTaskAttempt.getCompletionTime());
        assertNull(succeededTaskAttempt.getLeaseExpirationTime());
    }

    @Test
    void doesNotMarkAttemptSucceededForWrongWorker() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-2", Map.of("exampleOutput", "example text"), currentTime.plusSeconds(5), taskRun.getVersion(), taskAttempt.getVersion());

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");
        TaskAttemptSnapshot unchangedTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedTaskAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotMarkAttemptSucceededWithStaleVersion() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-1", Map.of("exampleOutput", "example text"), currentTime.plusSeconds(5), taskRun.getVersion(), taskAttempt.getVersion() + 1);

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
    }

    @Test
    void findsExpiredAttempt() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        assertTrue(stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").isEmpty());

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        ExpiredAttemptResult expiredAttemptResult = optionalExpiredAttemptResult.get();

        assertEquals("task-1", expiredAttemptResult.getTaskAttemptSnapshot().getTaskId());
        assertEquals(taskAttempt.getAttemptId(), expiredAttemptResult.getTaskAttemptSnapshot().getAttemptId());
    }

    @Test
    void doesNotPromoteRetryBeforeNextAttemptTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        Instant nextAttemptTime = retryTaskRun.getNextAttemptTime();

        assertEquals(1, retryTaskRun.getFailedExecutionCount());
        assertEquals(0, retryTaskRun.getLeaseRecoveryCount());

        mutableClock.setInstant(nextAttemptTime.minusMillis(1));

        Optional<TaskRunSnapshot> optionalRetryPromotionTaskRun = stateManager.tryPromoteNextEligibleRetry("368a79fc-23bf-4819-96af-f74590ebee7e", mutableClock.instant());

        assertTrue(optionalRetryPromotionTaskRun.isEmpty());

        TaskRunSnapshot finalTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(TaskRunStatus.RETRY_WAIT, finalTaskRun.getTaskRunStatus());
        assertEquals(nextAttemptTime, finalTaskRun.getNextAttemptTime());
    }

    @Test
    void promotesRetryAtNextAttemptTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        mutableClock.setInstant(retryTaskRun.getNextAttemptTime());

        Optional<TaskRunSnapshot> optionalRetryPromotionTaskRun = stateManager.tryPromoteNextEligibleRetry("368a79fc-23bf-4819-96af-f74590ebee7e", mutableClock.instant());

        assertTrue(optionalRetryPromotionTaskRun.isPresent());

        TaskRunSnapshot retryPromotionTaskRun = optionalRetryPromotionTaskRun.get();

        assertEquals(TaskRunStatus.READY, retryPromotionTaskRun.getTaskRunStatus());
        assertEquals(mutableClock.instant(), retryPromotionTaskRun.getReadyTime());
        assertNull(retryPromotionTaskRun.getNextAttemptTime());
    }

    @Test
    void claimsSecondAttemptAfterRetry() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot retryTaskRun = putTaskInRetryWait(stateManager);

        mutableClock.setInstant(retryTaskRun.getNextAttemptTime());

        TaskRunSnapshot readyTaskRun = stateManager.tryPromoteNextEligibleRetry("368a79fc-23bf-4819-96af-f74590ebee7e", mutableClock.instant()).orElseThrow();

        TaskAttemptSnapshotResult secondClaimResult = stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", mutableClock.instant(), "worker-2", mutableClock.instant().plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        TaskRunSnapshot taskRun = secondClaimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = secondClaimResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RUNNING, taskRun.getTaskRunStatus());
        assertEquals(2, taskRun.getAttemptCount());
        assertEquals(1, taskRun.getFailedExecutionCount());
        assertEquals(0, taskRun.getLeaseRecoveryCount());

        assertEquals(2, taskAttempt.getAttemptNumber());
        assertEquals("worker-2", taskAttempt.getWorkerId());

        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(2, taskAttempts.size());
        assertEquals(1, taskAttempts.get(0).getAttemptNumber());
        assertEquals(2, taskAttempts.get(1).getAttemptNumber());
    }

    @Test
    void doesNotFindAttemptBeforeLeaseExpires() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime().minusMillis(1));

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalExpiredAttemptResult.isEmpty());
    }

    @Test
    void findsAttemptWhenLeaseExpires() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        ExpiredAttemptResult expiredAttemptResult = optionalExpiredAttemptResult.get();

        assertEquals(taskAttempt.getAttemptId(), expiredAttemptResult.getTaskAttemptSnapshot().getAttemptId());
        assertEquals("task-1", expiredAttemptResult.getTaskRunSnapshot().getTaskId());
    }

    @Test
    void renewedAttemptDoesNotExpireAtOldExpirationTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Instant originalExpirationTime = taskAttempt.getLeaseExpirationTime();

        TaskAttemptSnapshot renewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion()).orElseThrow();

        assertTrue(renewedTaskAttempt.getLeaseExpirationTime().isAfter(originalExpirationTime));

        mutableClock.setInstant(originalExpirationTime);

        assertTrue(stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").isEmpty());
    }

    @Test
    void renewedAttemptExpiresAtNewExpirationTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        TaskAttemptSnapshot renewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion()).orElseThrow();

        mutableClock.setInstant(renewedTaskAttempt.getLeaseExpirationTime());

        Optional<ExpiredAttemptResult> optionalExpiredAttemptResult = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalExpiredAttemptResult.isPresent());

        assertEquals(taskAttempt.getAttemptId(), optionalExpiredAttemptResult.get().getTaskAttemptSnapshot().getAttemptId());
    }

    @Test
    void doesNotMarkAttemptSucceededAfterLeaseExpires() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<TaskRunSnapshot> optionalSucceededResult = stateManager.tryMarkAttemptSucceeded(taskAttempt.getAttemptId(), "worker-1", Map.of("exampleOutput", "example text"), mutableClock.instant(), taskRun.getVersion(), taskAttempt.getVersion());

        assertTrue(optionalSucceededResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");
        TaskAttemptSnapshot unchangedAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotRenewAttemptAtLeaseExpirationTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        Optional<TaskAttemptSnapshot> optionalRenewedTaskAttempt = stateManager.tryRenewAttemptLease(taskAttempt.getAttemptId(), "worker-1", Duration.ofSeconds(60), taskAttempt.getVersion());

        assertTrue(optionalRenewedTaskAttempt.isEmpty());
    }

    @Test
    void recoversExpiredAttemptForRetry() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Instant completionTime = mutableClock.instant();
        Instant nextAttemptTime = completionTime.plusSeconds(10);

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), completionTime, nextAttemptTime, expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptRetryRecoveryResult.isPresent());

        TaskAttemptSnapshotResult attemptRetryRecoveryResult = optionalAttemptRetryRecoveryResult.get();
        TaskRunSnapshot recoveredTaskRun = attemptRetryRecoveryResult.getTaskRunSnapshot();
        TaskAttemptSnapshot recoveredTaskAttempt = attemptRetryRecoveryResult.getTaskAttemptSnapshot();

        assertEquals(TaskRunStatus.RETRY_WAIT, recoveredTaskRun.getTaskRunStatus());
        assertEquals(nextAttemptTime, recoveredTaskRun.getNextAttemptTime());
        assertEquals(0, recoveredTaskRun.getFailedExecutionCount());
        assertEquals(1, recoveredTaskRun.getLeaseRecoveryCount());

        assertEquals(TaskAttemptStatus.ABANDONED, recoveredTaskAttempt.getTaskAttemptStatus());
        assertEquals(completionTime, recoveredTaskAttempt.getCompletionTime());
        assertNull(recoveredTaskAttempt.getLeaseExpirationTime());
    }

    @Test
    void claimsNewAttemptAfterExpiredAttemptRecovery() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult firstClaim = claimTask(stateManager);

        TaskAttemptSnapshot firstTaskAttempt = firstClaim.getTaskAttemptSnapshot();

        mutableClock.setInstant(firstTaskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Instant nextAttemptTime = mutableClock.instant().plusSeconds(10);

        TaskAttemptSnapshotResult attemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(firstTaskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), nextAttemptTime, expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion()).orElseThrow();

        mutableClock.setInstant(nextAttemptTime);

        TaskRunSnapshot readyTaskRun = stateManager.tryPromoteNextEligibleRetry("368a79fc-23bf-4819-96af-f74590ebee7e", mutableClock.instant()).orElseThrow();

        TaskAttemptSnapshotResult secondClaim = stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", mutableClock.instant(), "worker-2", mutableClock.instant().plusSeconds(30), readyTaskRun.getVersion())).orElseThrow();

        assertEquals(2, secondClaim.getTaskRunSnapshot().getAttemptCount());
        assertEquals(0, secondClaim.getTaskRunSnapshot().getFailedExecutionCount());
        assertEquals(1, secondClaim.getTaskRunSnapshot().getLeaseRecoveryCount());
        assertEquals(2, secondClaim.getTaskAttemptSnapshot().getAttemptNumber());

        List<TaskAttemptSnapshot> taskAttempts = stateManager.getTaskAttempts("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        assertEquals(2, taskAttempts.size());
        assertEquals(TaskAttemptStatus.ABANDONED, taskAttempts.get(0).getTaskAttemptStatus());
        assertEquals(TaskAttemptStatus.RUNNING, taskAttempts.get(1).getTaskAttemptStatus());
    }

    @Test
    void recoversExpiredAttemptForPermanentFailure() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptFailureRecoveryResult = stateManager.tryRecoverExpiredAttemptForPermanentFailure(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptFailureRecoveryResult.isPresent());

        TaskAttemptSnapshotResult attemptFailureRecoveryResult = optionalAttemptFailureRecoveryResult.get();

        TaskRunSnapshot recoveredTaskRun = attemptFailureRecoveryResult.getTaskRunSnapshot();

        assertEquals(TaskRunStatus.FAILED, recoveredTaskRun.getTaskRunStatus());
        assertEquals(0, recoveredTaskRun.getFailedExecutionCount());
        assertEquals(1, recoveredTaskRun.getLeaseRecoveryCount());
        assertEquals(TaskAttemptStatus.ABANDONED, attemptFailureRecoveryResult.getTaskAttemptSnapshot().getTaskAttemptStatus());

        assertEquals(mutableClock.instant(), attemptFailureRecoveryResult.getTaskAttemptSnapshot().getCompletionTime());

        assertNull(attemptFailureRecoveryResult.getTaskAttemptSnapshot().getLeaseExpirationTime());
    }

    @Test
    void doesNotRecoverExpiredAttemptWithStaleTaskAttemptVersion() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), mutableClock.instant().plusSeconds(10), expiredAttempt.getTaskRunSnapshot().getVersion(), expiredAttempt.getTaskAttemptSnapshot().getVersion() + 1);

        assertTrue(optionalAttemptRetryRecoveryResult.isEmpty());

        TaskRunSnapshot unchangedTaskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");
        TaskAttemptSnapshot unchangedTaskAttempt = stateManager.getAttempt(taskAttempt.getAttemptId());

        assertEquals(TaskRunStatus.RUNNING, unchangedTaskRun.getTaskRunStatus());
        assertEquals(0, unchangedTaskRun.getFailedExecutionCount());
        assertEquals(0, unchangedTaskRun.getLeaseRecoveryCount());
        assertEquals(TaskAttemptStatus.RUNNING, unchangedTaskAttempt.getTaskAttemptStatus());
    }

    @Test
    void doesNotRecoverExpiredAttemptWithStaleTaskRunVersion() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        mutableClock.setInstant(taskAttempt.getLeaseExpirationTime());

        ExpiredAttemptResult expiredAttempt = stateManager.findNextExpiredAttempt("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Optional<TaskAttemptSnapshotResult> optionalAttemptRetryRecoveryResult = stateManager.tryRecoverExpiredAttemptForRetry(taskAttempt.getAttemptId(), createLeaseRecoveryFailure(), mutableClock.instant(), mutableClock.instant().plusSeconds(10), expiredAttempt.getTaskRunSnapshot().getVersion() + 1, expiredAttempt.getTaskAttemptSnapshot().getVersion());

        assertTrue(optionalAttemptRetryRecoveryResult.isEmpty());
    }

    @Test
    void findsSuccessfulTaskPendingSuccessorProcessing() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> optionalSuccessorProcessingResult = stateManager.findNextPendingSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalSuccessorProcessingResult.isPresent());

        TaskRunSnapshot taskRun = optionalSuccessorProcessingResult.get();

        assertEquals(succeededTaskRun.getTaskId(), taskRun.getTaskId());
    }

    @Test
    void claimsSuccessorProcessing() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> optionalSuccessorProcessingClaimTaskRun = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingClaimTaskRun.isPresent());

        TaskRunSnapshot successorProcessingClaimTaskRun = optionalSuccessorProcessingClaimTaskRun.get();

        assertEquals(SuccessorProcessingStatus.PROCESSING, successorProcessingClaimTaskRun.getSuccessorProcessingStatus());

        assertEquals("scheduler-1", successorProcessingClaimTaskRun.getSchedulerId());
    }

    @Test
    void onlyClaimsSuccessorProcessingOnce() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Optional<TaskRunSnapshot> firstSuccessorProcessingClaimResult = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        Optional<TaskRunSnapshot> secondSuccessorProcessingClaimResult = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-2", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion());

        assertTrue(firstSuccessorProcessingClaimResult.isPresent());
        assertTrue(secondSuccessorProcessingClaimResult.isEmpty());
    }

    @Test
    void completesSuccessorProcessing() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        TaskRunSnapshot claimedSuccessorProcessingTaskRun = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", mutableClock.instant(), mutableClock.instant().plusSeconds(30), succeededTaskRun.getVersion()).orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingResult = stateManager.tryCompleteSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", claimedSuccessorProcessingTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingResult.isPresent());

        assertTrue(stateManager.findNextPendingSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e").isEmpty());
    }

    @Test
    void recoversExpiredSuccessorProcessing() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Instant leaseExpirationTime = mutableClock.instant().plusSeconds(30);

        TaskRunSnapshot claimedSuccessorProcessingTaskRun = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", mutableClock.instant(), leaseExpirationTime, succeededTaskRun.getVersion()).orElseThrow();

        mutableClock.setInstant(leaseExpirationTime);

        TaskRunSnapshot expiredSuccessorProcessingTaskRun = stateManager.findNextExpiredSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingRecoveryTaskRun = stateManager.tryRecoverSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", expiredSuccessorProcessingTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingRecoveryTaskRun.isPresent());

        Optional<TaskRunSnapshot> optionalPendingSuccessorProcessingTaskRun = stateManager.findNextPendingSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertTrue(optionalPendingSuccessorProcessingTaskRun.isPresent());
        assertEquals("task-1", optionalPendingSuccessorProcessingTaskRun.get().getTaskId());
    }

    @Test
    void claimsSuccessorProcessingAfterRecovery() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Instant leaseExpirationTime = mutableClock.instant().plusSeconds(30);

        stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", mutableClock.instant(), leaseExpirationTime, succeededTaskRun.getVersion()).orElseThrow();

        mutableClock.setInstant(leaseExpirationTime);

        TaskRunSnapshot expiredSuccessorProcessingTaskRun = stateManager.findNextExpiredSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e").orElseThrow();

        TaskRunSnapshot successorProcessingRecoveryTaskRun = stateManager.tryRecoverSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", expiredSuccessorProcessingTaskRun.getVersion()).orElseThrow();

        Optional<TaskRunSnapshot> optionalSuccessorProcessingClaim = stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-2", mutableClock.instant(), mutableClock.instant().plusSeconds(30), successorProcessingRecoveryTaskRun.getVersion());

        assertTrue(optionalSuccessorProcessingClaim.isPresent());
    }

    @Test
    void getsStartedWorkflowRunIds() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", null, createSingleTaskWorkflow());

        WorkflowRunSnapshot createdWorkflowRun = stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3)).orElseThrow();
        WorkflowRunSnapshot workflowRunToStart = stateManager.tryCreateWorkflowRun("468a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3)).orElseThrow();
        stateManager.tryCreateWorkflowRun("568a79fc-23bf-4819-96af-f74590ebee7e", compiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3)).orElseThrow();

        WorkflowRunSnapshot startedWorkflowRun = stateManager.tryStartWorkflowRun("468a79fc-23bf-4819-96af-f74590ebee7e", currentTime, workflowRunToStart.getVersion()).orElseThrow();
        stateManager.cancelWorkflow("568a79fc-23bf-4819-96af-f74590ebee7e", "Example cancellation", currentTime);

        List<String> startedWorkflowRunIds = stateManager.getStartedWorkflowRunIds();

        assertEquals(Set.of(createdWorkflowRun.getWorkflowRunId(), startedWorkflowRun.getWorkflowRunId()), Set.copyOf(startedWorkflowRunIds));
    }

    @Test
    void getsRetryWaitWakeUpTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot retryWaitTaskRun = putTaskInRetryWait(stateManager);

        List<Instant> workflowWakeUpTimes = stateManager.getWorkflowWakeUpTimes("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertEquals(List.of(retryWaitTaskRun.getNextAttemptTime()), workflowWakeUpTimes);
    }

    @Test
    void getsAttemptLeaseWakeUpTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        List<Instant> workflowWakeUpTimes = stateManager.getWorkflowWakeUpTimes("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertEquals(List.of(claimResult.getTaskAttemptSnapshot().getLeaseExpirationTime()), workflowWakeUpTimes);
    }

    @Test
    void getsSuccessorProcessingLeaseWakeUpTime() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        TaskRunSnapshot succeededTaskRun = succeedTask(stateManager);

        Instant leaseExpirationTime = currentTime.plusSeconds(30);

        stateManager.tryClaimSuccessorProcessing("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", "scheduler-1", currentTime, leaseExpirationTime, succeededTaskRun.getVersion()).orElseThrow();

        List<Instant> workflowWakeUpTimes = stateManager.getWorkflowWakeUpTimes("368a79fc-23bf-4819-96af-f74590ebee7e");

        assertEquals(List.of(leaseExpirationTime), workflowWakeUpTimes);
    }

    @Test
    void createsWorkflowRunWithSchedulerLease() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot workflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));

        WorkflowRunSnapshot storedWorkflowRun = stateManager.getWorkflowRun(workflowRun.getWorkflowRunId());

        assertEquals("scheduler-1", storedWorkflowRun.getSchedulerId());
        assertNotNull(storedWorkflowRun.getSchedulerLeaseExpirationTime());
        assertEquals(0, storedWorkflowRun.getSchedulerLeaseRound());
        assertTrue(stateManager.leasesWorkflowRun(workflowRun.getWorkflowRunId(), "scheduler-1"));
    }

    @Test
    void renewsOnlyValidActiveLeasesForScheduler() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot validWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));
        WorkflowRunSnapshot expiredWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));
        WorkflowRunSnapshot foreignWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-2", Duration.ofHours(1));
        WorkflowRunSnapshot terminalWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));

        stateManager.cancelWorkflow(terminalWorkflowRun.getWorkflowRunId(), "example cancellation", currentTime);

        expireSchedulerLease(stateManager, expiredWorkflowRun.getWorkflowRunId());

        Instant expiredLeaseExpirationTime = stateManager
                .getWorkflowRun(expiredWorkflowRun.getWorkflowRunId())
                .getSchedulerLeaseExpirationTime();

        Set<String> renewedWorkflowRunIds = stateManager.renewWorkflowRunLeases("scheduler-1", Duration.ofHours(2));

        WorkflowRunSnapshot renewedWorkflowRun = stateManager.getWorkflowRun(validWorkflowRun.getWorkflowRunId());

        assertEquals(Set.of(validWorkflowRun.getWorkflowRunId()), renewedWorkflowRunIds);
        assertTrue(renewedWorkflowRun.getSchedulerLeaseExpirationTime().isAfter(validWorkflowRun.getSchedulerLeaseExpirationTime()));
        assertEquals(validWorkflowRun.getSchedulerLeaseRound(), renewedWorkflowRun.getSchedulerLeaseRound());
        assertEquals(expiredLeaseExpirationTime, stateManager.getWorkflowRun(expiredWorkflowRun.getWorkflowRunId()).getSchedulerLeaseExpirationTime());
        assertEquals(foreignWorkflowRun.getSchedulerLeaseExpirationTime(), stateManager.getWorkflowRun(foreignWorkflowRun.getWorkflowRunId()).getSchedulerLeaseExpirationTime());
        assertEquals(terminalWorkflowRun.getSchedulerLeaseExpirationTime(), stateManager.getWorkflowRun(terminalWorkflowRun.getWorkflowRunId()).getSchedulerLeaseExpirationTime());
    }

    @Test
    void getsOnlyValidActiveLeasesForScheduler() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot createdWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));
        WorkflowRunSnapshot runningWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));
        WorkflowRunSnapshot expiredWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));
        WorkflowRunSnapshot terminalWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));

        createLeasedWorkflowRun(stateManager, "scheduler-2", Duration.ofHours(1));

        stateManager.tryStartWorkflowRun(runningWorkflowRun.getWorkflowRunId(), currentTime, runningWorkflowRun.getVersion()).orElseThrow();
        stateManager.cancelWorkflow(terminalWorkflowRun.getWorkflowRunId(), "example cancellation", currentTime);

        expireSchedulerLease(stateManager, expiredWorkflowRun.getWorkflowRunId());

        List<String> leasedWorkflowRunIds = stateManager.getLeasedWorkflowRunIds("scheduler-1");

        assertEquals(2, leasedWorkflowRunIds.size());
        assertEquals(Set.of(createdWorkflowRun.getWorkflowRunId(), runningWorkflowRun.getWorkflowRunId()), Set.copyOf(leasedWorkflowRunIds));
    }

    @Test
    void doesNotLeaseMissingForeignExpiredOrTerminalWorkflowRun() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot foreignWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-2", Duration.ofHours(1));
        WorkflowRunSnapshot expiredWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));
        WorkflowRunSnapshot terminalWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));

        stateManager.cancelWorkflow(terminalWorkflowRun.getWorkflowRunId(), "example cancellation", currentTime);

        expireSchedulerLease(stateManager, expiredWorkflowRun.getWorkflowRunId());

        assertFalse(stateManager.leasesWorkflowRun(UUID.randomUUID().toString(), "scheduler-1"));
        assertFalse(stateManager.leasesWorkflowRun(foreignWorkflowRun.getWorkflowRunId(), "scheduler-1"));
        assertFalse(stateManager.leasesWorkflowRun(expiredWorkflowRun.getWorkflowRunId(), "scheduler-1"));
        assertFalse(stateManager.leasesWorkflowRun(terminalWorkflowRun.getWorkflowRunId(), "scheduler-1"));
    }

    @Test
    void claimsExpiredWorkflowRunAndChangesOwner() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot workflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));

        expireSchedulerLease(stateManager, workflowRun.getWorkflowRunId());

        List<String> claimedWorkflowRunIds = stateManager.tryClaimExpiredWorkflowRuns("scheduler-2", Duration.ofHours(1), 25);

        WorkflowRunSnapshot claimedWorkflowRun = stateManager.getWorkflowRun(workflowRun.getWorkflowRunId());

        assertEquals(List.of(workflowRun.getWorkflowRunId()), claimedWorkflowRunIds);
        assertEquals("scheduler-2", claimedWorkflowRun.getSchedulerId());
        assertEquals(workflowRun.getSchedulerLeaseRound() + 1, claimedWorkflowRun.getSchedulerLeaseRound());
        assertTrue(stateManager.leasesWorkflowRun(workflowRun.getWorkflowRunId(), "scheduler-2"));
        assertFalse(stateManager.leasesWorkflowRun(workflowRun.getWorkflowRunId(), "scheduler-1"));
    }

    @Test
    void doesNotClaimValidOrTerminalWorkflowRuns() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot validWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofHours(1));
        WorkflowRunSnapshot terminalWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));

        stateManager.cancelWorkflow(terminalWorkflowRun.getWorkflowRunId(), "example cancellation", currentTime);

        expireSchedulerLease(stateManager, terminalWorkflowRun.getWorkflowRunId());

        List<String> claimedWorkflowRunIds = stateManager.tryClaimExpiredWorkflowRuns("scheduler-2", Duration.ofHours(1), 25);

        assertTrue(claimedWorkflowRunIds.isEmpty());
        assertEquals("scheduler-1", stateManager.getWorkflowRun(validWorkflowRun.getWorkflowRunId()).getSchedulerId());
        assertEquals("scheduler-1", stateManager.getWorkflowRun(terminalWorkflowRun.getWorkflowRunId()).getSchedulerId());
    }

    @Test
    void limitsExpiredWorkflowRunClaims() throws Exception {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        WorkflowRunSnapshot firstWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));
        WorkflowRunSnapshot secondWorkflowRun = createLeasedWorkflowRun(stateManager, "scheduler-1", Duration.ofMillis(1));

        expireSchedulerLease(stateManager, firstWorkflowRun.getWorkflowRunId());
        expireSchedulerLease(stateManager, secondWorkflowRun.getWorkflowRunId());

        List<String> firstClaimedWorkflowRunIds = stateManager.tryClaimExpiredWorkflowRuns("scheduler-2", Duration.ofHours(1), 1);
        List<String> secondClaimedWorkflowRunIds = stateManager.tryClaimExpiredWorkflowRuns("scheduler-3", Duration.ofHours(1), 1);

        assertEquals(1, firstClaimedWorkflowRunIds.size());
        assertEquals(1, secondClaimedWorkflowRunIds.size());
        assertNotEquals(firstClaimedWorkflowRunIds.get(0), secondClaimedWorkflowRunIds.get(0));
        assertEquals(Set.of(firstWorkflowRun.getWorkflowRunId(), secondWorkflowRun.getWorkflowRunId()), Set.of(firstClaimedWorkflowRunIds.get(0), secondClaimedWorkflowRunIds.get(0)));
        assertTrue(stateManager.leasesWorkflowRun(firstClaimedWorkflowRunIds.get(0), "scheduler-2"));
        assertTrue(stateManager.leasesWorkflowRun(secondClaimedWorkflowRunIds.get(0), "scheduler-3"));
    }

    @Test
    void rejectsInvalidSchedulerLeaseDurationsAndClaimLimit() {
        ExecutionStateManager stateManager = createStateManager(mutableClock);

        assertThrows(IllegalArgumentException.class, () -> stateManager.renewWorkflowRunLeases("scheduler-1", Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> stateManager.renewWorkflowRunLeases("scheduler-1", Duration.ofMillis(-1)));
        assertThrows(IllegalArgumentException.class, () -> stateManager.tryClaimExpiredWorkflowRuns("scheduler-1", Duration.ZERO, 1));
        assertThrows(IllegalArgumentException.class, () -> stateManager.tryClaimExpiredWorkflowRuns("scheduler-1", Duration.ofMillis(-1), 1));
        assertThrows(IllegalArgumentException.class, () -> stateManager.tryClaimExpiredWorkflowRuns("scheduler-1", Duration.ofHours(1), 0));
    }

    protected abstract ExecutionStateManager createStateManager(Clock clock);

    protected WorkflowRunSnapshot createWorkflowRun(ExecutionStateManager stateManager) {
        CompiledWorkflow compiledWorkflow = createSingleTaskWorkflow();

        CompiledWorkflowSnapshot storedCompiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow);

        return stateManager.tryCreateWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", storedCompiledWorkflow.getCompiledWorkflowId(), "scheduler-1", Duration.ofMinutes(3)).orElseThrow();
    }

    protected WorkflowRunSnapshot startWorkflow(ExecutionStateManager stateManager) {
        WorkflowRunSnapshot workflowRun = createWorkflowRun(stateManager);

        return stateManager.tryStartWorkflowRun("368a79fc-23bf-4819-96af-f74590ebee7e", currentTime, workflowRun.getVersion()).orElseThrow();
    }

    protected TaskRunSnapshot startWorkflowAndMarkTaskReady(ExecutionStateManager stateManager) {
        startWorkflow(stateManager);

        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        return stateManager.tryMarkTaskReady("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, taskRun.getVersion()).orElseThrow();
    }

    protected TaskAttemptSnapshotResult claimTask(ExecutionStateManager stateManager) {
        startWorkflowAndMarkTaskReady(stateManager);

        TaskRunSnapshot taskRun = stateManager.getTaskRun("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1");

        return stateManager.tryClaimTask(new TaskClaimRequest("368a79fc-23bf-4819-96af-f74590ebee7e", "task-1", currentTime, "worker-1", currentTime.plusSeconds(30), taskRun.getVersion())).orElseThrow();
    }

    protected CompiledWorkflow createSingleTaskWorkflow() {
        CompiledTask task = new CompiledTask("task-1", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false);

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

    protected TaskRunSnapshot putTaskInRetryWait(ExecutionStateManager stateManager) {
        TaskAttemptSnapshotResult claimResult = claimTask(stateManager);

        TaskRunSnapshot taskRun = claimResult.getTaskRunSnapshot();
        TaskAttemptSnapshot taskAttempt = claimResult.getTaskAttemptSnapshot();

        Instant completionTime = currentTime.plusSeconds(5);
        Instant nextAttemptTime = currentTime.plusSeconds(15);

        return stateManager.tryMarkAttemptWaitingForRetry(taskAttempt.getAttemptId(), "worker-1", createRetryableFailure(), completionTime, nextAttemptTime, taskRun.getVersion(), taskAttempt.getVersion()).orElseThrow();
    }

    protected TaskFailure createRetryableFailure() {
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

    protected TaskFailure createLeaseRecoveryFailure() {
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

    protected TaskRunSnapshot succeedTask(ExecutionStateManager stateManager) {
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

    protected WorkflowRunSnapshot createLeasedWorkflowRun(ExecutionStateManager stateManager, String schedulerId, Duration leaseDuration) {
        CompiledWorkflowSnapshot compiledWorkflow = stateManager.storeCompiledWorkflow("workflow-1", null, createSingleTaskWorkflow());

        return stateManager.tryCreateWorkflowRun(UUID.randomUUID().toString(), compiledWorkflow.getCompiledWorkflowId(), schedulerId, leaseDuration).orElseThrow();
    }

    protected void expireSchedulerLease(ExecutionStateManager stateManager, String workflowRunId) throws Exception {
        WorkflowRunSnapshot workflowRun = stateManager.getWorkflowRun(workflowRunId);
        mutableClock.setInstant(workflowRun.getSchedulerLeaseExpirationTime());
    }
}
