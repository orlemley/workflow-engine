package engine.execution;

import engine.compilation.CompiledTask;
import engine.compilation.CompiledWorkflow;
import engine.policy.RetryDelayCalculator;
import engine.policy.RetryPolicy;
import engine.policy.TaskLeasePolicy;
import engine.resolution.TaskInputResolver;
import engine.state.*;
import engine.support.MutableClock;
import engine.task.ConditionOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.text.html.Option;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TaskSchedulerTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock clock = new MutableClock(currentTime, ZoneOffset.UTC);
    private TaskLeasePolicy attemptLeasePolicy;
    private TaskLeasePolicy successorProcessingLeasePolicy;
    private RetryDelayCalculator retryDelayCalculator;
    private ConditionEvaluator conditionEvaluator;
    private TaskInputResolver taskInputResolver;
    private ExecutionStateManager stateManager;
    private WorkflowWakeUpService workflowWakeUpService;
    private TaskDispatcher taskDispatcher;

    @BeforeEach
    void setUp() {
        attemptLeasePolicy = mock(TaskLeasePolicy.class);
        successorProcessingLeasePolicy = mock(TaskLeasePolicy.class);
        retryDelayCalculator = mock(RetryDelayCalculator.class);
        conditionEvaluator = mock(ConditionEvaluator.class);
        taskInputResolver = mock(TaskInputResolver.class);
        stateManager = mock(ExecutionStateManager.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        taskDispatcher = mock(TaskDispatcher.class);
    }

    @Test
    void startsCreatedWorkflowAndInitializesRootTask() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot createdWorkflowRun = mock(WorkflowRunSnapshot.class);
        WorkflowRunSnapshot runningWorkflowRun = mock(WorkflowRunSnapshot.class);

        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        when(createdWorkflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.CREATED);
        when(createdWorkflowRun.getVersion()).thenReturn(1L);
        when(runningWorkflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(runningWorkflowRun.getVersion()).thenReturn(2L);
        when(compiledWorkflow.getRootTaskIds()).thenReturn(Set.of("task-1"));

        prepareWorkflow(createdWorkflowRun, compiledWorkflow);

        TaskRunSnapshot rootTaskRun = mock(TaskRunSnapshot.class);

        CompiledTask rootCompiledTask = mock(CompiledTask.class);

        when(rootTaskRun.getTaskId()).thenReturn("task-1");
        when(rootTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.PENDING);
        when(rootTaskRun.getVersion()).thenReturn(1L);
        when(rootCompiledTask.getCompiledTaskCondition()).thenReturn(null);
        when(compiledWorkflow.getRootTaskIds()).thenReturn(Set.of("task-1"));
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-1", rootCompiledTask));
        when(stateManager.getTaskRun("workflow-run-1", "task-1")).thenReturn(rootTaskRun);
        when(stateManager.tryMarkTaskReady("workflow-run-1", "task-1", currentTime, 1L)).thenReturn(Optional.of(rootTaskRun));

        when(stateManager.getWorkflowRun("workflow-run-1")).thenReturn(
                createdWorkflowRun,
                createdWorkflowRun,
                runningWorkflowRun
        );

        when(stateManager.tryStartWorkflowRun("workflow-run-1", currentTime, 1L)).thenReturn(Optional.of(runningWorkflowRun));
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        whenTryCompleteReturnNotReady(runningWorkflowRun);

        WorkflowRunSnapshot returnedWorkflowSnapshot = scheduler.advanceWorkflow("workflow-run-1");

        assertSame(runningWorkflowRun, returnedWorkflowSnapshot);

        verify(stateManager).tryStartWorkflowRun("workflow-run-1", currentTime, 1L);
        verify(stateManager).tryMarkTaskReady("workflow-run-1", "task-1", currentTime, 1L);
    }

    @Test
    void promotesEligibleRetry() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        TaskRunSnapshot promotedTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(
                Optional.of(promotedTaskRun),
                Optional.empty()
        );

        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager, times(2)).tryPromoteNextEligibleRetry("workflow-run-1", currentTime);
    }

    @Test
    void claimsAndDispatchesReadyTask() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledTask compiledTask = mock(CompiledTask.class);

        TaskRunSnapshot readyTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedTaskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot taskAttempt = mock(TaskAttemptSnapshot.class);

        TaskDispatcher.DispatchReservation reservation = mock(TaskDispatcher.DispatchReservation.class);

        TaskAttemptSnapshotResult claimResult = new TaskAttemptSnapshotResult(claimedTaskRun, taskAttempt);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(readyTaskRun.getTaskId()).thenReturn("task-1");
        when(readyTaskRun.getVersion()).thenReturn(2L);
        when(claimedTaskRun.getTaskId()).thenReturn("task-1");
        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getLeaseExpirationTime()).thenReturn(currentTime.plusSeconds(30));
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-1", compiledTask));

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(attemptLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());

        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.of(readyTaskRun), Optional.empty());
        when(taskDispatcher.tryReserve()).thenReturn(Optional.of(reservation));
        when(stateManager.tryClaimTask(any())).thenReturn(Optional.of(claimResult));

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryClaimTask(argThat(request -> request.getWorkflowRunId().equals("workflow-run-1") && request.getTaskId().equals("task-1") && request.getStartTime().equals(currentTime) && request.getLeaseExpirationTime().equals(currentTime.plusSeconds(30)) && request.getExpectedVersion() == 2L));
        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", currentTime.plusSeconds(30));
        verify(reservation).dispatch(compiledTask, claimResult);
    }

    @Test
    void doesNotClaimReadyTaskWithoutDispatcherCapacity() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        TaskRunSnapshot readyTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());

        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.of(readyTaskRun));
        when(taskDispatcher.tryReserve()).thenReturn(Optional.empty());

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager, never()).tryClaimTask(any());
    }

    @Test
    void releasesAttemptWhenDispatchIsRejected() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledTask compiledTask = mock(CompiledTask.class);

        TaskRunSnapshot readyTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedTaskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot taskAttempt = mock(TaskAttemptSnapshot.class);

        TaskDispatcher.DispatchReservation reservation = mock(TaskDispatcher.DispatchReservation.class);

        TaskAttemptSnapshotResult claimResult = new TaskAttemptSnapshotResult(claimedTaskRun, taskAttempt);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(readyTaskRun.getTaskId()).thenReturn("task-1");
        when(readyTaskRun.getVersion()).thenReturn(2L);
        when(claimedTaskRun.getTaskId()).thenReturn("task-1");
        when(claimedTaskRun.getVersion()).thenReturn(3L);
        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getWorkerId()).thenReturn("worker-1");
        when(taskAttempt.getVersion()).thenReturn(3L);
        when(taskAttempt.getLeaseExpirationTime()).thenReturn(currentTime.plusSeconds(30));
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-1", compiledTask));

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(attemptLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());

        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(
                Optional.of(readyTaskRun),
                Optional.empty()
        );

        when(taskDispatcher.tryReserve()).thenReturn(Optional.of(reservation));
        when(stateManager.tryClaimTask(any())).thenReturn(Optional.of(claimResult));

        doThrow(new RejectedExecutionException()).when(reservation).dispatch(compiledTask, claimResult);

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryReleaseUndispatchedAttempt("attempt-1", "worker-1", currentTime, 3L, 3L);
    }

    @Test
    void recoversExpiredAttemptForRetry() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledTask compiledTask = mock(CompiledTask.class);
        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskRunSnapshot expiredTaskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot expiredTaskAttempt = mock(TaskAttemptSnapshot.class);

        ExpiredAttemptResult expiredAttemptResult = mock(ExpiredAttemptResult.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(expiredAttemptResult.getTaskRunSnapshot()).thenReturn(expiredTaskRun);
        when(expiredAttemptResult.getTaskAttemptSnapshot()).thenReturn(expiredTaskAttempt);
        when(expiredAttemptResult.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(expiredTaskRun.getVersion()).thenReturn(4L);
        when(expiredTaskAttempt.getTaskId()).thenReturn("task-1");
        when(expiredTaskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(expiredTaskAttempt.getAttemptNumber()).thenReturn(1);
        when(expiredTaskAttempt.getVersion()).thenReturn(5L);
        when(compiledTask.getRetryPolicy()).thenReturn(retryPolicy);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-1", compiledTask));

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(
                Optional.of(expiredAttemptResult),
                Optional.empty()
        );

        when(retryDelayCalculator.calculate(retryPolicy, 1)).thenReturn(Duration.ofSeconds(10));
        when(stateManager.tryRecoverExpiredAttemptForRetry(anyString(), any(), any(), any(), anyLong(), anyLong())).thenReturn(Optional.of(mock(TaskAttemptSnapshotResult.class)));

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryRecoverExpiredAttemptForRetry(eq("attempt-1"), argThat(taskFailure -> taskFailure.getType() == TaskFailureType.ENGINE && taskFailure.getPhase() == TaskFailurePhase.LEASE_RECOVERY && taskFailure.getRetryability() == Retryability.RETRYABLE), eq(currentTime), eq(currentTime.plusSeconds(10)), eq(4L), eq(5L));
    }

    @Test
    void recoversExpiredAttemptForPermanentFailure() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledTask compiledTask = mock(CompiledTask.class);
        RetryPolicy retryPolicy = RetryPolicy.fixedDelay(3, 1000);

        TaskRunSnapshot expiredTaskRun = mock(TaskRunSnapshot.class);
        TaskAttemptSnapshot expiredTaskAttempt = mock(TaskAttemptSnapshot.class);

        ExpiredAttemptResult expiredAttemptResult = mock(ExpiredAttemptResult.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(expiredAttemptResult.getTaskRunSnapshot()).thenReturn(expiredTaskRun);
        when(expiredAttemptResult.getTaskAttemptSnapshot()).thenReturn(expiredTaskAttempt);
        when(expiredAttemptResult.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(expiredTaskRun.getVersion()).thenReturn(4L);
        when(expiredTaskAttempt.getTaskId()).thenReturn("task-1");
        when(expiredTaskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(expiredTaskAttempt.getAttemptNumber()).thenReturn(3);
        when(expiredTaskAttempt.getVersion()).thenReturn(5L);
        when(compiledTask.getRetryPolicy()).thenReturn(retryPolicy);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-1", compiledTask));

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(
                Optional.of(expiredAttemptResult),
                Optional.empty()
        );

        when(stateManager.tryRecoverExpiredAttemptForPermanentFailure(anyString(), any(), any(), anyLong(), anyLong())).thenReturn(Optional.of(mock(TaskAttemptSnapshotResult.class)));

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryRecoverExpiredAttemptForPermanentFailure(eq("attempt-1"), argThat(taskFailure -> taskFailure.getType() == TaskFailureType.ENGINE && taskFailure.getPhase() == TaskFailurePhase.LEASE_RECOVERY && taskFailure.getRetryability() == Retryability.RETRYABLE), eq(currentTime), eq(4L), eq(5L));
    }

    @Test
    void marksSuccessorReadyWhenAllPredecessorsSucceeded() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        TaskRunSnapshot completedTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedSuccessorProcessingTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot successorTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(completedTaskRun.getTaskId()).thenReturn("task-1");
        when(completedTaskRun.getVersion()).thenReturn(2L);
        when(claimedSuccessorProcessingTaskRun.getVersion()).thenReturn(3L);
        when(successorTaskRun.getTaskId()).thenReturn("task-2");
        when(successorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.PENDING);
        when(successorTaskRun.getVersion()).thenReturn(4L);

        CompiledTask successorCompiledTask = mock(CompiledTask.class);

        when(successorCompiledTask.getCompiledTaskCondition()).thenReturn(null);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-2", successorCompiledTask));

        when(compiledWorkflow.getSuccessors()).thenReturn(
                Map.of(
                        "task-1", Set.of("task-2"),
                        "task-2", Set.of()
                )
        );

        when(compiledWorkflow.getPredecessors()).thenReturn(
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of("task-1")
                )
        );

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(
                Optional.of(completedTaskRun),
                Optional.empty()
        );

        when(successorProcessingLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));
        when(stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", currentTime, currentTime.plusSeconds(30), 2L)).thenReturn(Optional.of(claimedSuccessorProcessingTaskRun));

        when(stateManager.getTaskRuns("workflow-run-1")).thenReturn(
                Map.of(
                        "task-1", completedTaskRun,
                        "task-2", successorTaskRun
                )
        );

        when(completedTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.SUCCEEDED);
        when(stateManager.tryMarkTaskReady("workflow-run-1", "task-2", currentTime, 4L)).thenReturn(Optional.of(successorTaskRun));
        when(stateManager.tryCompleteSuccessorProcessing("workflow-run-1", "task-1", 3L)).thenReturn(Optional.of(completedTaskRun));

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryMarkTaskReady("workflow-run-1", "task-2", currentTime, 4L);
        verify(stateManager).tryCompleteSuccessorProcessing("workflow-run-1", "task-1", 3L);
    }

    @Test
    void doesNotMarkSuccessorReadyWhilePredecessorIsRunning() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        TaskRunSnapshot completedTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot runningPredecessorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot successorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedSuccessorProcessingTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(completedTaskRun.getTaskId()).thenReturn("task-1");
        when(completedTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.SUCCEEDED);
        when(completedTaskRun.getVersion()).thenReturn(2L);
        when(runningPredecessorTaskRun.getTaskId()).thenReturn("task-2");
        when(runningPredecessorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.RUNNING);
        when(successorTaskRun.getTaskId()).thenReturn("task-3");
        when(successorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.PENDING);
        when(successorTaskRun.getVersion()).thenReturn(4L);
        when(claimedSuccessorProcessingTaskRun.getVersion()).thenReturn(3L);

        CompiledTask successorCompiledTask = mock(CompiledTask.class);

        when(successorCompiledTask.getCompiledTaskCondition()).thenReturn(null);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-3", successorCompiledTask));

        when(compiledWorkflow.getSuccessors()).thenReturn(
                Map.of(
                        "task-1", Set.of("task-3"),
                        "task-2", Set.of("task-3"),
                        "task-3", Set.of()
                )
        );

        when(compiledWorkflow.getPredecessors()).thenReturn(
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of(),
                        "task-3", Set.of("task-1", "task-2")
                )
        );

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(
                Optional.of(completedTaskRun),
                Optional.empty()
        );

        when(successorProcessingLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));

        when(stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", currentTime, currentTime.plusSeconds(30), 2L)).thenReturn(Optional.of(claimedSuccessorProcessingTaskRun));

        when(stateManager.getTaskRuns("workflow-run-1")).thenReturn(
                Map.of(
                        "task-1", completedTaskRun,
                        "task-2", runningPredecessorTaskRun,
                        "task-3", successorTaskRun
                )
        );

        when(stateManager.tryCompleteSuccessorProcessing("workflow-run-1", "task-1", 3L)).thenReturn(Optional.of(completedTaskRun));

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager, never()).tryMarkTaskReady(anyString(), eq("task-3"), any(), anyLong());
        verify(stateManager, never()).tryMarkTaskSkipped(anyString(), eq("task-3"), eq(TaskSkipType.FAILURE), anyString(), any(), anyLong());
        verify(stateManager).tryCompleteSuccessorProcessing("workflow-run-1", "task-1", 3L);
    }

    @Test
    void skipsSuccessorWhenPredecessorFailed() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        TaskRunSnapshot completedTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot failedPredecessorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot successorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot skippedSuccessorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedSuccessorProcessingTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(completedTaskRun.getTaskId()).thenReturn("task-1");
        when(completedTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.SUCCEEDED);
        when(completedTaskRun.getVersion()).thenReturn(2L);
        when(failedPredecessorTaskRun.getTaskId()).thenReturn("task-2");
        when(failedPredecessorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.FAILED);
        when(successorTaskRun.getTaskId()).thenReturn("task-3");
        when(successorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.PENDING);
        when(successorTaskRun.getVersion()).thenReturn(4L);
        when(claimedSuccessorProcessingTaskRun.getVersion()).thenReturn(3L);

        CompiledTask successorCompiledTask = mock(CompiledTask.class);

        when(successorCompiledTask.getCompiledTaskCondition()).thenReturn(null);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-3", successorCompiledTask));

        when(compiledWorkflow.getSuccessors()).thenReturn(
                Map.of(
                        "task-1", Set.of("task-3"),
                        "task-2", Set.of("task-3"),
                        "task-3", Set.of()
                )
        );

        when(compiledWorkflow.getPredecessors()).thenReturn(
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of(),
                        "task-3", Set.of("task-1", "task-2")
                )
        );

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(
                Optional.of(completedTaskRun),
                Optional.empty()
        );

        when(successorProcessingLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));

        when(stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", currentTime, currentTime.plusSeconds(30), 2L)).thenReturn(Optional.of(claimedSuccessorProcessingTaskRun));

        when(stateManager.getTaskRuns("workflow-run-1")).thenReturn(
                Map.of(
                        "task-1", completedTaskRun,
                        "task-2", failedPredecessorTaskRun,
                        "task-3", successorTaskRun
                )
        );

        when(stateManager.tryMarkTaskSkipped(eq("workflow-run-1"), eq("task-3"), eq(TaskSkipType.FAILURE), anyString(), eq(currentTime), eq(4L))).thenReturn(Optional.of(skippedSuccessorTaskRun));
        when(stateManager.tryCompleteSuccessorProcessing("workflow-run-1", "task-1", 3L)).thenReturn(Optional.of(completedTaskRun));

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryMarkTaskSkipped(eq("workflow-run-1"), eq("task-3"), eq(TaskSkipType.FAILURE), argThat(reason -> reason.contains("task-2")), eq(currentTime), eq(4L));
        verify(stateManager, never()).tryMarkTaskReady(anyString(), eq("task-3"), any(), anyLong());
    }

    @Test
    void releasesSuccessorProcessingWhenSuccessorTransitionConflicts() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        TaskRunSnapshot completedTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot successorTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot claimedSuccessorProcessingTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(completedTaskRun.getTaskId()).thenReturn("task-1");
        when(completedTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.SUCCEEDED);
        when(completedTaskRun.getVersion()).thenReturn(2L);
        when(successorTaskRun.getTaskId()).thenReturn("task-2");
        when(successorTaskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.PENDING);
        when(successorTaskRun.getVersion()).thenReturn(4L);
        when(claimedSuccessorProcessingTaskRun.getVersion()).thenReturn(3L);

        CompiledTask successorCompiledTask = mock(CompiledTask.class);

        when(successorCompiledTask.getCompiledTaskCondition()).thenReturn(null);
        when(compiledWorkflow.getCompiledTasks()).thenReturn(Map.of("task-2", successorCompiledTask));

        when(compiledWorkflow.getSuccessors()).thenReturn(
                Map.of(
                        "task-1", Set.of("task-2"),
                        "task-2", Set.of()
                )
        );

        when(compiledWorkflow.getPredecessors()).thenReturn(
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of("task-1")
                )
        );

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());

        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.of(completedTaskRun), Optional.empty());
        when(successorProcessingLeasePolicy.getInitialExpirationTime(currentTime)).thenReturn(currentTime.plusSeconds(30));
        when(stateManager.tryClaimSuccessorProcessing("workflow-run-1", "task-1", "scheduler-1", currentTime, currentTime.plusSeconds(30), 2L)).thenReturn(Optional.of(claimedSuccessorProcessingTaskRun));

        when(stateManager.getTaskRuns("workflow-run-1")).thenReturn(
                Map.of(
                        "task-1", completedTaskRun,
                        "task-2", successorTaskRun
                )
        );

        when(stateManager.tryMarkTaskReady("workflow-run-1", "task-2", currentTime, 4L)).thenReturn(Optional.empty());

        WorkflowRunSnapshot completedWorkflowRun = mock(WorkflowRunSnapshot.class);
        when(stateManager.tryCompleteWorkflowRun(eq("workflow-run-1"), any(), anyLong())).thenReturn(WorkflowCompletionResult.completed(completedWorkflowRun));

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryReleaseSuccessorProcessing(eq("workflow-run-1"), eq("task-1"), eq("scheduler-1"), eq(3L));

        verify(stateManager, never()).tryCompleteSuccessorProcessing(anyString(), anyString(), anyLong());
    }

    @Test
    void recoversExpiredSuccessorProcessing() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        TaskRunSnapshot expiredTaskRun = mock(TaskRunSnapshot.class);
        TaskRunSnapshot recoveredTaskRun = mock(TaskRunSnapshot.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);
        when(workflowRun.getVersion()).thenReturn(1L);
        when(expiredTaskRun.getTaskId()).thenReturn("task-1");
        when(expiredTaskRun.getVersion()).thenReturn(5L);

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());

        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(
                Optional.of(expiredTaskRun),
                Optional.empty()
        );

        when(stateManager.tryRecoverSuccessorProcessing("workflow-run-1", "task-1", 5L)).thenReturn(Optional.of(recoveredTaskRun));

        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        whenTryCompleteReturnNotReady(workflowRun);

        scheduler.advanceWorkflow("workflow-run-1");

        verify(stateManager).tryRecoverSuccessorProcessing("workflow-run-1", "task-1", 5L);
    }

    @Test
    void retriesWorkflowAdvanceWhenCompletionConflicts() {
        TaskScheduler scheduler = createScheduler();

        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        WorkflowRunSnapshot completedWorkflow = mock(WorkflowRunSnapshot.class);

        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);

        when(workflowRun.getVersion()).thenReturn(1L);

        when(completedWorkflow.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.SUCCEEDED);

        when(completedWorkflow.getVersion()).thenReturn(2L);

        prepareWorkflow(workflowRun, compiledWorkflow);

        when(stateManager.findNextExpiredAttempt("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextExpiredSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.tryPromoteNextEligibleRetry("workflow-run-1", currentTime)).thenReturn(Optional.empty());
        when(stateManager.findNextReadyTask("workflow-run-1")).thenReturn(Optional.empty());
        when(stateManager.findNextPendingSuccessorProcessing("workflow-run-1")).thenReturn(Optional.empty());

        WorkflowCompletionResult conflictWorkflowCompletionResult = mock(WorkflowCompletionResult.class);
        WorkflowCompletionResult completedWorkflowCompletionResult = mock(WorkflowCompletionResult.class);

        when(conflictWorkflowCompletionResult.getWorkflowCompletionStatus()).thenReturn(WorkflowCompletionStatus.CONFLICT);
        when(completedWorkflowCompletionResult.getWorkflowCompletionStatus()).thenReturn(WorkflowCompletionStatus.COMPLETED);
        when(completedWorkflowCompletionResult.getWorkflowRunSnapshot()).thenReturn(completedWorkflow);

        when(stateManager.tryCompleteWorkflowRun(eq("workflow-run-1"), eq(currentTime), anyLong())).thenReturn(conflictWorkflowCompletionResult, completedWorkflowCompletionResult);

        WorkflowRunSnapshot returnedWorkflowCompletionSnapshot = scheduler.advanceWorkflow("workflow-run-1");

        assertSame(completedWorkflow, returnedWorkflowCompletionSnapshot);

        verify(stateManager, times(2)).tryCompleteWorkflowRun(eq("workflow-run-1"), eq(currentTime), anyLong());
    }

    private TaskScheduler createScheduler() {
        return new TaskScheduler(clock, "scheduler-1", attemptLeasePolicy, successorProcessingLeasePolicy, retryDelayCalculator, conditionEvaluator, taskInputResolver, stateManager, workflowWakeUpService, taskDispatcher);
    }

    private void prepareWorkflow(WorkflowRunSnapshot workflowRun, CompiledWorkflow compiledWorkflow) {
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);

        when(workflowRun.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(compiledWorkflowSnapshot.getCompiledWorkflow()).thenReturn(compiledWorkflow);
        when(stateManager.getWorkflowRun("workflow-run-1")).thenReturn(workflowRun);
        when(stateManager.getCompiledWorkflow("compiled-workflow-1")).thenReturn(compiledWorkflowSnapshot);
    }

    private void whenTryCompleteReturnNotReady(WorkflowRunSnapshot workflowRun) {
        when(stateManager.tryCompleteWorkflowRun(eq("workflow-run-1"), any(), anyLong())).thenReturn(WorkflowCompletionResult.notReady(workflowRun));
    }
}