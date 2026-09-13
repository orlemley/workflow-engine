package workflow.engine.state;

import workflow.engine.compilation.CompiledWorkflow;

import java.time.Instant;

public class CompiledWorkflowSnapshot {
    private final String compiledWorkflowId;
    private final String workflowId;
    private final String workflowName;
    private final String compiledWorkflowHash;
    private final CompiledWorkflow compiledWorkflow;
    private final Instant creationTime;

    public CompiledWorkflowSnapshot(String compiledWorkflowId, String workflowId, String workflowName, String compiledWorkflowHash, CompiledWorkflow compiledWorkflow, Instant creationTime) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (compiledWorkflowHash == null || compiledWorkflowHash.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow hash cannot be null or blank");
        }

        if (compiledWorkflow == null) {
            throw new IllegalArgumentException("Compiled workflow cannot be null");
        }

        if (creationTime == null) {
            throw new IllegalArgumentException("Creation time cannot be null");
        }

        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.compiledWorkflowHash = compiledWorkflowHash;
        this.compiledWorkflow = compiledWorkflow;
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

    public String getCompiledWorkflowHash() {
        return compiledWorkflowHash;
    }

    public CompiledWorkflow getCompiledWorkflow() {
        return compiledWorkflow;
    }

    public Instant getCreationTime() {
        return creationTime;
    }
}