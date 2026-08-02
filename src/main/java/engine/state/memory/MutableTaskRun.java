package engine.state.memory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.Instant;
import engine.execution.TaskFailure;
import engine.state.TaskRunSnapshot;
import engine.state.TaskRunStatus;
import engine.state.SuccessorProcessingStatus;

class MutableTaskRun {
    private final String workflowRunId;
    private final String taskId;
    private final String idempotencyKey;
    private final Instant creationTime;

    private TaskRunStatus taskRunStatus;
    private SuccessorProcessingStatus successorProcessingStatus;
    private int attemptCount;
    private Map<String, Object> resolvedInput;
    private Map<String, Object> output;
    private TaskFailure lastFailure;
    private Instant nextAttemptTime;
    private Instant readyTime;
    private Instant startTime;
    private Instant completionTime;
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
        this.attemptCount = 0;
        this.version = 0;
    }

    public TaskRunSnapshot getSnapshot() {
        return new TaskRunSnapshot(
                workflowRunId,
                taskId,
                taskRunStatus,
                successorProcessingStatus,
                attemptCount,
                idempotencyKey,
                resolvedInput,
                output,
                lastFailure,
                nextAttemptTime,
                creationTime,
                readyTime,
                startTime,
                completionTime,
                cancellationReason,
                skipReason,
                version
        );
    }

    String getTaskId() {
        return taskId;
    }

    TaskRunStatus getTaskRunStatus() {
        return taskRunStatus;
    }

    int getAttemptCount() {
        return attemptCount;
    }

    Map<String, Object> getResolvedInput() {
        return resolvedInput;
    }

    Instant getNextAttemptTime() {
        return nextAttemptTime;
    }

    Instant getStartTime() {
        return startTime;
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

    void setResolvedInput(Map<String, Object> resolvedInput) {
        this.resolvedInput = Collections.unmodifiableMap(new LinkedHashMap<>(resolvedInput));
    }

    void setOutput(Map<String, Object> output) {
        this.output = Collections.unmodifiableMap(new LinkedHashMap<>(output));
    }

    void setLastFailure(TaskFailure lastFailure) {
        this.lastFailure = lastFailure;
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

    void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    void setSkipReason(String skipReason) {
        this.skipReason = skipReason;
    }

    void incrementVersion() {
        this.version++;
    }
}