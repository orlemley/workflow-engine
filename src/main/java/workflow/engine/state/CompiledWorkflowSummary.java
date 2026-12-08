package workflow.engine.state;

import java.time.Instant;

public class CompiledWorkflowSummary {
    private final String compiledWorkflowId;
    private final String workflowId;
    private final String workflowName;
    private final Instant creation_time;

    public CompiledWorkflowSummary(String compiledWorkflowId, String workflowId, String workflowName, Instant creation_time) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (workflowName == null || workflowName.isBlank()) {
            throw new IllegalArgumentException("Workflow name cannot be null or blank");
        }

        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.creation_time = creation_time;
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

    public Instant getCreation_time() {
        return creation_time;
    }
}