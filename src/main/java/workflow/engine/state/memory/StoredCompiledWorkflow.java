package workflow.engine.state.memory;

import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.CompiledWorkflowSummary;

import java.time.Instant;

class StoredCompiledWorkflow {
    private final String compiledWorkflowId;
    private final String workflowId;
    private final String workflowName;
    private final String compiledWorkflowHash;
    private final CompiledWorkflow compiledWorkflow;
    private final Instant creationTime;

    StoredCompiledWorkflow(String compiledWorkflowId, String workflowId, String workflowName, String compiledWorkflowHash, CompiledWorkflow compiledWorkflow, Instant creationTime) {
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

    public CompiledWorkflowSnapshot getSnapshot() {
        return new CompiledWorkflowSnapshot(
                compiledWorkflowId,
                workflowId,
                workflowName,
                compiledWorkflowHash,
                compiledWorkflow,
                creationTime
        );
    }

    public CompiledWorkflowSummary getSummary() {
        return new CompiledWorkflowSummary(
                compiledWorkflowId,
                workflowId,
                workflowName,
                creationTime
        );
    }

    String getCompiledWorkflowId() {
        return compiledWorkflowId;
    }

    String getWorkflowId() {
        return workflowId;
    }

    String getWorkflowName() {
        return workflowName;
    }

    String getCompiledWorkflowHash() {
        return compiledWorkflowHash;
    }

    CompiledWorkflow getCompiledWorkflow() {
        return compiledWorkflow;
    }

    Instant getCreationTime() {
        return creationTime;
    }
}