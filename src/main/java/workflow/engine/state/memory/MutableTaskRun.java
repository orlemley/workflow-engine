package workflow.engine.state.memory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.Instant;
import workflow.engine.execution.TaskFailure;
import workflow.engine.execution.TaskSkipType;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.state.TaskRunStatus;
import workflow.engine.state.SuccessorProcessingStatus;

class MutableTaskRun {
    private final String workflowRunId;
    private final String taskId;
    private final String idempotencyKey;
    private final Instant creationTime;

    private TaskRunStatus taskRunStatus;
    private SuccessorProcessingStatus successorProcessingStatus;
    private int attemptCount;
    private int failedExecutionCount;
    private int leaseRecoveryCount;
    private Map<String, Object> resolvedInput;
    private Map<String, Object> output;
    private TaskFailure lastFailure;
    private String schedulerId;
    private Instant successorProcessingLeaseExpirationTime;
    private Instant nextAttemptTime;
    private Instant readyTime;
    private Instant startTime;
    private Instant completionTime;
    private TaskSkipType taskSkipType;
    private String skipReason;
    private String cancellationReason;
    private long version;

    MutableTaskRun(String workflowRunId, String taskId, String idempotencyKey, Instant creationTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency key cannot be null or blank");
        }

        if (creationTime == null) {
            throw new IllegalArgumentException("Task run creation time cannot be null");
        }

        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.idempotencyKey = idempotencyKey;
        this.creationTime = creationTime;
        this.taskRunStatus = TaskRunStatus.PENDING;
        this.successorProcessingStatus = SuccessorProcessingStatus.NOT_REQUIRED;
        this.attemptCount = 0;
        this.failedExecutionCount = 0;
        this.leaseRecoveryCount = 0;
        this.version = 0;
    }

    public TaskRunSnapshot getSnapshot() {
        return new TaskRunSnapshot(
                workflowRunId,
                taskId,
                taskRunStatus,
                successorProcessingStatus,
                attemptCount,
                failedExecutionCount,
                leaseRecoveryCount,
                idempotencyKey,
                resolvedInput,
                output,
                lastFailure,
                schedulerId,
                successorProcessingLeaseExpirationTime,
                nextAttemptTime,
                creationTime,
                readyTime,
                startTime,
                completionTime,
                taskSkipType,
                skipReason,
                cancellationReason,
                version
        );
    }

    String getTaskId() {
        return taskId;
    }

    TaskRunStatus getTaskRunStatus() {
        return taskRunStatus;
    }

    SuccessorProcessingStatus getSuccessorProcessingStatus() {
        return successorProcessingStatus;
    }

    int getAttemptCount() {
        return attemptCount;
    }

    int getFailedExecutionCount() {
        return failedExecutionCount;
    }

    int getLeaseRecoveryCount() {
        return leaseRecoveryCount;
    }

    Map<String, Object> getResolvedInput() {
        return resolvedInput;
    }

    String getSchedulerId() {
        return schedulerId;
    }

    Instant getSuccessorProcessingLeaseExpirationTime() {
        return successorProcessingLeaseExpirationTime;
    }

    Instant getNextAttemptTime() {
        return nextAttemptTime;
    }

    Instant getStartTime() {
        return startTime;
    }

    String getCancellationReason() {
        return cancellationReason;
    }

    long getVersion() {
        return version;
    }

    void setTaskRunStatus(TaskRunStatus taskRunStatus) {
        this.taskRunStatus = taskRunStatus;
    }

    void setSuccessorProcessingStatus(SuccessorProcessingStatus successorProcessingStatus) {
        this.successorProcessingStatus = successorProcessingStatus;
    }

    void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    void incrementFailedExecutionCount() {
        this.failedExecutionCount++;
    }

    void incrementLeaseRecoveryCount() {
        this.leaseRecoveryCount++;
    }

    void setResolvedInput(Map<String, Object> resolvedInput) {
        this.resolvedInput = Collections.unmodifiableMap(new LinkedHashMap<>(resolvedInput));
    }

    void setOutput(Map<String, Object> output) {
        this.output = output == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(output));
    }

    void setLastFailure(TaskFailure lastFailure) {
        this.lastFailure = lastFailure;
    }

    void setSchedulerId(String schedulerId) {
        this.schedulerId = schedulerId;
    }

    void setSuccessorProcessingLeaseExpirationTime(Instant successorProcessingLeaseExpirationTime) {
        this.successorProcessingLeaseExpirationTime = successorProcessingLeaseExpirationTime;
    }

    void setNextAttemptTime(Instant nextAttemptTime) {
        this.nextAttemptTime = nextAttemptTime;
    }

    void setReadyTime(Instant readyTime) {
        this.readyTime = readyTime;
    }

    void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    void setCompletionTime(Instant completionTime) {
        this.completionTime = completionTime;
    }

    void setTaskSkipType(TaskSkipType taskSkipType) {
        this.taskSkipType = taskSkipType;
    }

    void setSkipReason(String skipReason) {
        this.skipReason = skipReason;
    }

    void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    void incrementVersion() {
        this.version++;
    }
}