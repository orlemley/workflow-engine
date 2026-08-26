package workflow.engine.state.memory;

import java.time.Instant;

public class RetryWaitEntry implements Comparable<RetryWaitEntry> {
    private final Instant nextAttemptTime;
    private final String workflowRunId;
    private final String taskId;
    private final long version;

    public RetryWaitEntry(Instant nextAttemptTime, String workflowRunId, String taskId, long version) {
        if (nextAttemptTime == null) {
            throw new IllegalArgumentException("Next attempt time cannot be null");
        }

        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (version < 0) {
            throw new IllegalArgumentException("Version cannot be less than 0");
        }

        this.nextAttemptTime = nextAttemptTime;
        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.version = version;
    }

    @Override
    public int compareTo(RetryWaitEntry entry) {
        int timeComparison = nextAttemptTime.compareTo(entry.getNextAttemptTime());

        if (timeComparison != 0) {
            return timeComparison;
        }

        int workflowRunIdComparison = workflowRunId.compareTo(entry.getWorkflowRunId());

        if (workflowRunIdComparison != 0) {
            return workflowRunIdComparison;
        }

        int taskIdComparison = taskId.compareTo(entry.getTaskId());

        if (taskIdComparison != 0) {
            return taskIdComparison;
        }

        return Long.compare(version, entry.getVersion());
    }

    public Instant getNextAttemptTime() {
        return nextAttemptTime;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public long getVersion() {
        return version;
    }
}