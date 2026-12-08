package workflow.engine.state;

import java.time.Instant;

public class CompiledWorkflowSummary {
    private final String compiledWorkflowId;
    private final String workflowId;
    private final String workflowName;
    private final Instant creationTime;

    public CompiledWorkflowSummary(String compiledWorkflowId, String workflowId, String workflowName, Instant creationTime) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (workflowName == null || workflowName.isBlank()) {
            throw new IllegalArgumentException("Workflow name cannot be null or blank");
        }

        if (creationTime == null) {
            throw new IllegalArgumentException("Creation time cannot be null");
        }

        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.creationTime = creationTime;
    }

    public String getCompiledWorkflowId() {
        return compiledWorkflowId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public String getWorkflowName() {
        return workflowName;
    }

    public Instant getCreationTime() {
        return creationTime;
    }
}