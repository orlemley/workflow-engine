package workflow.engine.state.memory;

import workflow.engine.state.WorkflowRunSnapshot;
import workflow.engine.state.WorkflowRunStatus;

import java.time.Instant;

class MutableWorkflowRun {
    private final String workflowRunId;
    private final String compiledWorkflowId;
    private final Instant creationTime;
    private String schedulerId;
    private Instant schedulerLeaseExpirationTime;

    private WorkflowRunStatus workflowRunStatus;
    private Instant startTime;
    private Instant completionTime;
    String cancellationReason;
    long schedulerLeaseRound;
    long version;

    MutableWorkflowRun(String workflowRunId, String compiledWorkflowId, Instant creationTime, String schedulerId, Instant schedulerLeaseExpirationTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (creationTime == null) {
            throw new IllegalArgumentException("Created at time cannot be null");
        }

        this.workflowRunId = workflowRunId;
        this.compiledWorkflowId = compiledWorkflowId;
        this.creationTime = creationTime;
        this.schedulerId = schedulerId;
        this.schedulerLeaseExpirationTime = schedulerLeaseExpirationTime;
        this.workflowRunStatus = WorkflowRunStatus.CREATED;
        this.schedulerLeaseRound = 0;
        this.version = 0;
    }

    public WorkflowRunSnapshot getSnapshot() {
        return new WorkflowRunSnapshot(
                workflowRunId,
                compiledWorkflowId,
                workflowRunStatus,
                creationTime,
                startTime,
                completionTime,
                cancellationReason,
                schedulerId,
                schedulerLeaseExpirationTime,
                schedulerLeaseRound,
                version
        );
    }

    String getWorkflowRunId() {
        return workflowRunId;
    }

    String getCompiledWorkflowId() {
        return compiledWorkflowId;
    }

    Instant getCreationTime() {
        return creationTime;
    }

    WorkflowRunStatus getWorkflowRunStatus() {
        return workflowRunStatus;
    }

    Instant getCompletionTime() {
        return completionTime;
    }

    Instant getStartTime() {
        return startTime;
    }

    String getSchedulerId() {
        return schedulerId;
    }

    Instant getSchedulerLeaseExpirationTime() {
        return schedulerLeaseExpirationTime;
    }

    long getSchedulerLeaseRound() {
        return schedulerLeaseRound;
    }

    long getVersion() {
        return version;
    }

    public void setWorkflowRunStatus(WorkflowRunStatus workflowRunStatus) {
        this.workflowRunStatus = workflowRunStatus;
    }

    public void setCompletionTime(Instant completionTime) {
        this.completionTime = completionTime;
    }

    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }

    public void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }

    public void setSchedulerId(String schedulerId) {
        this.schedulerId = schedulerId;
    }

    public void setSchedulerLeaseExpirationTime(Instant schedulerLeaseExpirationTime) {
        this.schedulerLeaseExpirationTime = schedulerLeaseExpirationTime;
    }

    public void incrementSchedulerLeaseRound() {
        this.schedulerLeaseRound++;
    }

    public void incrementVersion() {
        this.version++;
    }
}