package workflow.engine.state.memory;

import java.time.Instant;

public class SuccessorProcessingLeaseExpirationEntry implements Comparable<SuccessorProcessingLeaseExpirationEntry> {
    private final Instant leaseExpirationTime;
    private final String workflowRunId;
    private final String taskId;
    private final long taskVersion;

    public SuccessorProcessingLeaseExpirationEntry(Instant leaseExpirationTime, String workflowRunId, String taskId, long taskVersion) {
        if (leaseExpirationTime == null) {
            throw new IllegalArgumentException("Lease expiration time cannot be null");
        }

        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (taskVersion < 0) {
            throw new IllegalArgumentException("Task version cannot be less than 0");
        }

        this.leaseExpirationTime = leaseExpirationTime;
        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.taskVersion = taskVersion;
    }

    @Override
    public int compareTo(SuccessorProcessingLeaseExpirationEntry entry) {
        int leaseExpirationTimeComparison = leaseExpirationTime.compareTo(entry.getLeaseExpirationTime());

        if (leaseExpirationTimeComparison != 0) {
            return leaseExpirationTimeComparison;
        }

        int workflowRunIdComparison = workflowRunId.compareTo(entry.getWorkflowRunId());

        if (workflowRunIdComparison != 0) {
            return workflowRunIdComparison;
        }

        int taskIdComparison = taskId.compareTo(entry.getTaskId());

        if (taskIdComparison != 0) {
            return taskIdComparison;
        }

        return Long.compare(taskVersion, entry.getTaskVersion());
    }

    public Instant getLeaseExpirationTime() {
        return leaseExpirationTime;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public long getTaskVersion() {
        return taskVersion;
    }
}