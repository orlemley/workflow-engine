package engine.state.memory;

import engine.execution.TaskFailure;
import engine.state.WorkflowRunSnapshot;
import engine.state.WorkflowRunStatus;

import java.time.Instant;

class MutableWorkflowRun {
    private final String workflowRunId;
    private final String compiledWorkflowId;
    private final Instant creationTime;

    private WorkflowRunStatus workflowRunStatus;
    private Instant startTime;
    private Instant completionTime;
    String cancellationReason;
    TaskFailure workflowFailure;

    long version;

    MutableWorkflowRun(String workflowRunId, String compiledWorkflowId, Instant creationTime) {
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
        this.workflowRunStatus = WorkflowRunStatus.CREATED;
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
                workflowFailure,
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

    public void setWorkflowFailure(TaskFailure workflowFailure) {
        this.workflowFailure = workflowFailure;
    }

    public void incrementVersion() {
        this.version++;
    }
}