package engine.state;

import java.time.Instant;
import engine.execution.TaskFailure;

public class WorkflowRunSnapshot {
    private final String workflowRunId;
    private final String compiledWorkflowId;
    private final WorkflowRunStatus workflowRunStatus;
    private final Instant creationTime;
    private final Instant startTime;
    private final Instant completionTime;
    private final String cancellationReason;
    private final TaskFailure workflowFailure;
    private final long version;

    public WorkflowRunSnapshot(String workflowRunId, String compiledWorkflowId, WorkflowRunStatus workflowRunStatus, Instant creationTime, Instant startTime, Instant completionTime, String cancellationReason, TaskFailure workflowFailure, long version) {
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
        this.workflowFailure = workflowFailure;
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

    public TaskFailure getWorkflowFailure() {
        return workflowFailure;
    }

    public long getVersion() {
        return version;
    }
}