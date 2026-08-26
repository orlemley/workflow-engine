package workflow.engine.state;

import java.time.Instant;

public class TaskClaimRequest {
    private final String workflowRunId;
    private final String taskId;
    private final Instant startTime;
    private final String workerId;
    private final Instant leaseExpirationTime;
    private final long expectedVersion;

    public TaskClaimRequest(String workflowRunId, String taskId, Instant startTime, String workerId, Instant leaseExpirationTime, long expectedVersion) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (startTime == null) {
            throw new IllegalArgumentException("Attempt start time cannot be null");
        }

        if (workerId == null || workerId.isBlank()) {
            throw new IllegalArgumentException("Worker id cannot be null or blank");
        }

        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (expectedVersion < 0) {
            throw new IllegalArgumentException("Expected version cannot be less than 0");
        }

        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.startTime = startTime;
        this.workerId = workerId;
        this.leaseExpirationTime = leaseExpirationTime;
        this.expectedVersion = expectedVersion;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public String getWorkerId() {
        return workerId;
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public long getExpectedVersion() {
        return expectedVersion;
    }
}