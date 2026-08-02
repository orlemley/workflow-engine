package engine.state;

import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import engine.compilation.CompiledWorkflow;
import engine.execution.TaskFailure;

public interface ExecutionStateManager {

    CompiledWorkflowSnapshot storeCompiledWorkflow(
            String workflowId,
            CompiledWorkflow compiledWorkflow
    );

    CompiledWorkflowSnapshot getCompiledWorkflow(
            String compiledWorkflowId
    );

    WorkflowRunSnapshot createWorkflowRun(
            String workflowRunId,
            String compiledWorkflowId
    );

    WorkflowRunSnapshot getWorkflowRun(
            String workflowRunId
    );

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

    Optional<TaskRunSnapshot> tryPromoteRetry(
            String workflowRunId,
            String taskId,
            Instant readyTime,
            long expectedVersion);

    Optional<TaskAttemptSnapshotResult> tryClaimTask(
            TaskClaimRequest request
    );

    Optional<TaskAttemptSnapshotResult> tryRecordResolvedInput(
            String workflowRunId,
            String taskId,
            String attemptId,
            Map<String, Object> resolvedInput,
            long expectedTaskRunVersion,
            long expectedTaskAttemptVersion
    );

    TaskRunSnapshot markAttemptSucceeded(
            String attemptId,
            Map<String, Object> output,
            Instant completionTime
    );

    TaskRunSnapshot markAttemptWaitingForRetry(
            String attemptId,
            TaskFailure taskFailure,
            Instant completionTime,
            Instant nextAttemptTime
    );

    TaskRunSnapshot markAttemptPermanentlyFailed(
            String attemptId,
            TaskFailure taskFailure,
            Instant completionTime
    );

    TaskRunSnapshot markAttemptRequiresAttention(
            String attemptId,
            TaskFailure taskFailure,
            Instant completionTime
    );

    TaskRunSnapshot markTaskFailedBeforeAttempt(
            String workflowRunId,
            String taskId,
            TaskFailure taskFailure,
            Instant completionTime
    );

    Optional<TaskRunSnapshot> tryMarkTaskSkipped(
            String workflowRunId,
            String taskId,
            String reason,
            Instant completionTime,
            long expectedVersion
    );

    WorkflowRunSnapshot cancelWorkflow(
            String workflowRunId,
            String reason,
            Instant completionTime
    );
}