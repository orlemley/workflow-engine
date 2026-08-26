package workflow.engine.state.memory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.Instant;
import workflow.engine.execution.TaskFailure;
import workflow.engine.state.TaskAttemptSnapshot;
import workflow.engine.state.TaskAttemptStatus;

public class MutableTaskAttempt {
    private final String attemptId;
    private final String workflowRunId;
    private final String taskId;
    private final int attemptNumber;
    private final Instant startTime;

    private TaskAttemptStatus taskAttemptStatus;
    private Instant completionTime;
    private Map<String, Object> output;
    private TaskFailure taskFailure;
    private String cancellationReason;
    private String workerId;
    private Instant leaseExpirationTime;
    private long version;

    MutableTaskAttempt(String attemptId, String workflowRunId, String taskId, int attemptNumber, Instant startTime, String workerId, Instant leaseExpirationTime) {
        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (attemptNumber < 1) {
            throw new IllegalArgumentException("Attempt number cannot be less than 1");
        }

        if (startTime == null) {
            throw new IllegalArgumentException("Started at time cannot be null");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        this.attemptId = attemptId;
        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.attemptNumber = attemptNumber;
        this.startTime = startTime;
        this.taskAttemptStatus = TaskAttemptStatus.RUNNING;
        this.workerId = workerId;
        this.leaseExpirationTime = leaseExpirationTime;
        this.version = 0;
    }

    public TaskAttemptSnapshot getSnapshot() {
        return new TaskAttemptSnapshot(
                attemptId,
                workflowRunId,
                taskId,
                attemptNumber,
                taskAttemptStatus,
                startTime,
                completionTime,
                output,
                taskFailure,
                cancellationReason,
                workerId,
                leaseExpirationTime,
                version
        );
    }

    String getAttemptId() {
        return attemptId;
    }

    String getWorkflowRunId() {
        return workflowRunId;
    }

    String getTaskId() {
        return taskId;
    }

    TaskAttemptStatus getTaskAttemptStatus() {
        return taskAttemptStatus;
    }

    String getWorkerId() {
        return workerId;
    }

    Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    long getVersion() {
        return version;
    }

    void setTaskAttemptStatus(TaskAttemptStatus taskAttemptStatus) {
        this.taskAttemptStatus = taskAttemptStatus;
    }

    void setCompletionTime(Instant completionTime) {
        this.completionTime = completionTime;
    }

    void setOutput(Map<String, Object> output) {
        this.output = output == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(output));
    }

    void setTaskFailure(TaskFailure taskFailure) {
        this.taskFailure = taskFailure;
    }

    void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    void setWorkerId(String workerId) {
        this.workerId = workerId;
    }

    void setLeaseExpirationTime(Instant leaseExpirationTime) {
        this.leaseExpirationTime = leaseExpirationTime;
    }

    void incrementVersion() {
        this.version++;
    }
}