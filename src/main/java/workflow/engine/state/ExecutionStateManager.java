package workflow.engine.state;

import java.time.Duration;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.Set;

import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskSkipType;
import workflow.engine.execution.WorkflowCompletionResult;

public interface ExecutionStateManager {

    CompiledWorkflowSnapshot storeCompiledWorkflow(
            String workflowId,
            String workflowName,
            CompiledWorkflow compiledWorkflow
    );

    CompiledWorkflowSnapshot getCompiledWorkflow(
            String compiledWorkflowId
    );

    Map<String, CompiledWorkflowSnapshot> getCompiledWorkflows();

    Map<String, CompiledWorkflowSnapshot> getCompiledWorkflowsByWorkflowIds(
            Set<String> workflowIds
    );

    CompiledWorkflowSummary getCompiledWorkflowSummary(
            String compiledWorkflowId
    );

    Map<String, CompiledWorkflowSummary> getCompiledWorkflowSummariesByWorkflowIds(
            Set<String> workflowIds
    );

    Optional<WorkflowRunSnapshot> tryCreateWorkflowRun(
            String workflowRunId,
            String compiledWorkflowId,
            String schedulerId,
            Duration schedulerLeaseDuration
    );

    WorkflowRunSnapshot getWorkflowRun(
            String workflowRunId
    );

    Map<String, WorkflowRunSnapshot> getWorkflowRuns();

    Map<String, WorkflowRunSnapshot> getWorkflowRunsByWorkflowIds(
            Set<String> workflowIds
    );

    List<String> getStartedWorkflowRunIds();

    Optional<WorkflowRunSnapshot> tryStartWorkflowRun(
            String workflowRunId,
            Instant startTime,
            long expectedVersion
    );

    TaskRunSnapshot getTaskRun(
            String workflowRunId,
            String taskId
    );

    Map<String, TaskRunSnapshot> getTaskRuns(
            String workflowRunId
    );

    TaskAttemptSnapshot getAttempt(
            String attemptId
    );

    List<TaskAttemptSnapshot> getTaskAttempts(
            String workflowRunId,
            String taskId
    );

    Optional<TaskRunSnapshot> tryMarkTaskReady(
            String workflowRunId,
            String taskId,
            Instant readyTime,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> findNextReadyTask(
            String workflowRunId
    );

    Optional<TaskRunSnapshot> tryPromoteNextEligibleRetry(
            String workflowRunId,
            Instant readyTime
    );

    Optional<TaskAttemptSnapshotResult> tryClaimTask(
            TaskClaimRequest request
    );

    Optional<TaskAttemptSnapshot> tryRenewAttemptLease(
            String attemptId,
            String workerId,
            Duration leaseDuration,
            long expectedVersion
    );

    Optional<ExpiredAttemptResult> findNextExpiredAttempt(
            String workflowRunId
    );

    Optional<TaskAttemptSnapshotResult> tryRecordResolvedInput(
            String workflowRunId,
            String taskId,
            String attemptId,
            Map<String, Object> resolvedInput,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> tryMarkAttemptSucceeded(
            String attemptId,
            String workerId,
            Map<String, Object> output,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> findNextPendingSuccessorProcessing(
            String workflowRunId
    );

    Optional<TaskRunSnapshot> tryClaimSuccessorProcessing(
            String workflowRunId,
            String taskId,
            String schedulerId,
            Instant claimTime,
            Instant leaseExpirationTime,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> tryCompleteSuccessorProcessing(
            String workflowRunId,
            String taskId,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> tryReleaseSuccessorProcessing(
            String workflowRunId,
            String taskId,
            String schedulerId,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> tryRecoverSuccessorProcessing(
            String workflowRunId,
            String taskId,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> findNextExpiredSuccessorProcessing(
            String workflowRunId
    );

    Optional<TaskRunSnapshot> tryMarkAttemptWaitingForRetry(
            String attemptId,
            String workerId,
            TaskFailure taskFailure,
            Instant completionTime,
            Instant nextAttemptTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> tryMarkAttemptPermanentlyFailed(
            String attemptId,
            String workerId,
            TaskFailure taskFailure,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> tryMarkAttemptRequiresAttention(
            String attemptId,
            String workerId,
            TaskFailure taskFailure,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> tryMarkTaskFailedBeforeAttempt(
            String workflowRunId,
            String taskId,
            TaskFailure taskFailure,
            Instant completionTime,
            long expectedVersion
    );

    Optional<TaskAttemptSnapshotResult> tryRecoverExpiredAttemptForRetry(
            String attemptId,
            TaskFailure taskFailure,
            Instant completionTime,
            Instant nextAttemptTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskAttemptSnapshotResult> tryRecoverExpiredAttemptForPermanentFailure(
            String attemptId,
            TaskFailure taskFailure,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskRunSnapshot> tryMarkTaskSkipped(
            String workflowRunId,
            String taskId,
            TaskSkipType taskSkipType,
            String skipReason,
            Instant completionTime,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> tryMarkTaskCancelledBeforeAttempt(
            String workflowRunId,
            String taskId,
            String cancellationReason,
            Instant completionTime,
            long expectedVersion
    );

    Optional<TaskRunSnapshot> tryMarkAttemptCancelled(
            String attemptId,
            String workerId,
            String cancellationReason,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    Optional<TaskAttemptSnapshotResult> tryReleaseUndispatchedAttempt(
            String attemptId,
            String workerId,
            Instant completionTime,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    WorkflowCompletionResult tryCompleteWorkflowRun(
            String workflowRunId,
            Instant currentTime,
            long expectedVersion
    );

    WorkflowRunSnapshot cancelWorkflow(
            String workflowRunId,
            String reason,
            Instant completionTime
    );

    List<Instant> getWorkflowWakeUpTimes(
            String workflowRunId
    );

    Set<String> renewWorkflowRunLeases(
            String schedulerId,
            Duration schedulerLeaseDuration
    );

    List<String> tryClaimExpiredWorkflowRuns(
            String schedulerId,
            Duration schedulerLeaseDuration,
            int limit
    );

    List<String> getLeasedWorkflowRunIds(
            String schedulerId
    );

    boolean leasesWorkflowRun(
            String workflowRunId,
            String schedulerId
    );
}