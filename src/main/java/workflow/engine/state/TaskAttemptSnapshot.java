package workflow.engine.state;

import workflow.engine.execution.TaskFailure;

import java.time.Instant;
import java.util.Map;

public class TaskAttemptSnapshot {
    private final String attemptId;
    private final String workflowRunId;
    private final String taskId;
    private final int attemptNumber;
    private final TaskAttemptStatus taskAttemptStatus;
    private final Instant startTime;
    private final Instant completionTime;
    private final Map<String, Object> output;
    private final TaskFailure taskFailure;
    private final String cancellationReason;
    private final String workerId;
    private final Instant leaseExpirationTime;
    private final long version;

    public TaskAttemptSnapshot(String attemptId, String workflowRunId, String taskId, int attemptNumber, TaskAttemptStatus taskAttemptStatus, Instant startTime, Instant completionTime, Map<String, Object> output, TaskFailure taskFailure, String cancellationReason, String workerId, Instant leaseExpirationTime, long version) {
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

        if (taskAttemptStatus == null) {
            throw new IllegalArgumentException("Task attempt status cannot be null");
        }

        if (startTime == null) {
            throw new IllegalArgumentException("Started at time cannot be null");
        }

        if (version < 0) {
            throw new IllegalArgumentException("Task attempt version cannot be less than 0");
        }

        this.attemptId = attemptId;
        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.attemptNumber = attemptNumber;
        this.taskAttemptStatus = taskAttemptStatus;
        this.startTime = startTime;
        this.completionTime = completionTime;
        this.output = output == null ? Map.of() : output;
        this.taskFailure = taskFailure;
        this.cancellationReason = cancellationReason;
        this.workerId = workerId;
        this.leaseExpirationTime = leaseExpirationTime;
        this.version = version;
    }

    public String getAttemptId() {
        return attemptId;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public TaskAttemptStatus getTaskAttemptStatus() {
        return taskAttemptStatus;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getCompletionTime() {
        return completionTime;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public TaskFailure getTaskFailure() {
        return taskFailure;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public String getWorkerId() {
        return workerId;
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public long getVersion() {
        return version;
    }
}