package workflow.engine.state;

import java.time.Instant;

public class WorkflowRunSnapshot {
    private final String workflowRunId;
    private final String compiledWorkflowId;
    private final WorkflowRunStatus workflowRunStatus;
    private final Instant creationTime;
    private final Instant startTime;
    private final Instant completionTime;
    private final String cancellationReason;
    private final String schedulerId;
    private final Instant schedulerLeaseExpirationTime;
    private final long schedulerLeaseRound;
    private final long version;

    public WorkflowRunSnapshot(String workflowRunId, String compiledWorkflowId, WorkflowRunStatus workflowRunStatus, Instant creationTime, Instant startTime, Instant completionTime, String cancellationReason, String schedulerId, Instant schedulerLeaseExpirationTime, long schedulerLeaseRound, long version) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (workflowRunStatus == null) {
            throw new IllegalArgumentException("Workflow run status cannot be null");
        }

        if (creationTime == null) {
            throw new IllegalArgumentException("Created at time cannot be null");
        }

        if (schedulerLeaseRound < 0) {
            throw new IllegalArgumentException("Scheduler lease round cannot be less than 0");
        }

        if (version < 0) {
            throw new IllegalArgumentException("Workflow run version cannot be less than 0");
        }

        this.workflowRunId = workflowRunId;
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowRunStatus = workflowRunStatus;
        this.creationTime = creationTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
        this.cancellationReason = cancellationReason;
        this.schedulerId = schedulerId;
        this.schedulerLeaseExpirationTime = schedulerLeaseExpirationTime;
        this.schedulerLeaseRound = schedulerLeaseRound;
        this.version = version;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getCompiledWorkflowId() {
        return compiledWorkflowId;
    }

    public WorkflowRunStatus getWorkflowRunStatus() {
        return workflowRunStatus;
    }

    public Instant getCreationTime() {
        return creationTime;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getCompletionTime() {
        return completionTime;
    }

    public String getCancellationReason() {
        return cancellationReason;
    }

    public String getSchedulerId() {
        return schedulerId;
    }

    public Instant getSchedulerLeaseExpirationTime() {
        return schedulerLeaseExpirationTime;
    }

    public long getSchedulerLeaseRound() {
        return schedulerLeaseRound;
    }

    public long getVersion() {
        return version;
    }
}