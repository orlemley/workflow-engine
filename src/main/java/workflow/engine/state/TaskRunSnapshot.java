package workflow.engine.state;

import java.util.Map;
import java.time.Instant;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskSkipType;

public class TaskRunSnapshot {
    private final String workflowRunId;
    private final String taskId;
    private final TaskRunStatus taskRunStatus;
    private final SuccessorProcessingStatus successorProcessingStatus;
    private final int attemptCount;
    private final int failedExecutionCount;
    private final int leaseRecoveryCount;
    private final String idempotencyKey;
    private final Map<String, Object> resolvedInput;
    private final Map<String, Object> output;
    private final TaskFailure lastFailure;
    private final String schedulerId;
    private final Instant successorProcessingLeaseExpirationTime;
    private final Instant nextAttemptTime;
    private final Instant creationTime;
    private final Instant readyTime;
    private final Instant startTime;
    private final Instant completionTime;
    private final TaskSkipType taskSkipType;
    private final String skipReason;
    private final String cancellationReason;

    private final long version;

    public TaskRunSnapshot(String workflowRunId, String taskId, TaskRunStatus taskRunStatus, SuccessorProcessingStatus successorProcessingStatus, int attemptCount, int failedExecutionCount, int leaseRecoveryCount, String idempotencyKey, Map<String, Object> resolvedInput, Map<String, Object> output, TaskFailure lastFailure, String schedulerId, Instant successorProcessingLeaseExpirationTime, Instant nextAttemptTime, Instant creationTime, Instant readyTime, Instant startTime, Instant completionTime, TaskSkipType taskSkipType, String skipReason, String cancellationReason,  long version) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (taskRunStatus == null) {
            throw new IllegalArgumentException("Task run status cannot be null");
        }

        if (successorProcessingStatus == null) {
            throw new IllegalArgumentException("Successor processing status cannot be null");
        }

        if (attemptCount < 0) {
            throw new IllegalArgumentException("Attempt count cannot be less than 0");
        }

        if (failedExecutionCount < 0) {
            throw new IllegalArgumentException("Failed execution count cannot be less than 0");
        }

        if (leaseRecoveryCount < 0) {
            throw new IllegalArgumentException("Lease recovery count cannot be less than 0");
        }

        if (version < 0) {
            throw new IllegalArgumentException("Task run version cannot be less than 1");
        }

        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.taskRunStatus = taskRunStatus;
        this.successorProcessingStatus = successorProcessingStatus;
        this.attemptCount = attemptCount;
        this.failedExecutionCount = failedExecutionCount;
        this.leaseRecoveryCount = leaseRecoveryCount;
        this.idempotencyKey = idempotencyKey;
        this.resolvedInput = resolvedInput;
        this.output = output == null ? Map.of() : output;
        this.lastFailure = lastFailure;
        this.schedulerId = schedulerId;
        this.successorProcessingLeaseExpirationTime = successorProcessingLeaseExpirationTime;
        this.nextAttemptTime = nextAttemptTime;
        this.creationTime = creationTime;
        this.readyTime = readyTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
        this.taskSkipType = taskSkipType;
        this.skipReason = skipReason;
        this.cancellationReason = cancellationReason;
        this.version = version;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskRunStatus getTaskRunStatus() {
        return taskRunStatus;
    }

    public SuccessorProcessingStatus getSuccessorProcessingStatus() {
        return successorProcessingStatus;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public int getFailedExecutionCount() {
        return failedExecutionCount;
    }

    public int getLeaseRecoveryCount() {
        return leaseRecoveryCount;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Map<String, Object> getResolvedInput() {
        return resolvedInput;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public TaskFailure getLastFailure() {
        return lastFailure;
    }

    public String getSchedulerId() {
        return schedulerId;
    }

    public Instant getSuccessorProcessingLeaseExpirationTime() {
        return successorProcessingLeaseExpirationTime;
    }

    public Instant getNextAttemptTime() {
        return nextAttemptTime;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    public Instant getReadyTime() {
        return readyTime;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getCompletionTime() {
        return completionTime;
    }

    public String getSkipReason() {
        return skipReason;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public TaskSkipType getTaskSkipType() {
        return taskSkipType;
    }

    public long getVersion() {
        return version;
    }
}