package engine.state;

import engine.compilation.OutputReference;

import java.util.Objects;

public class WorkflowHashKey {
    private final String workflowId;
    private final String compiledWorkflowHash;

    public WorkflowHashKey(String workflowId, String compiledWorkflowHash) {
        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        if (compiledWorkflowHash == null || compiledWorkflowHash.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow hash cannot be null or blank");
        }

        this.workflowId = workflowId;
        this.compiledWorkflowHash = compiledWorkflowHash;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof WorkflowHashKey)) {
            return false;
        }

        WorkflowHashKey workflowHashKey = (WorkflowHashKey) object;

        return workflowId.equals(workflowHashKey.workflowId) && compiledWorkflowHash.equals(workflowHashKey.compiledWorkflowHash);
    }

    @Override
    public int hashCode() {
        return Objects.hash(workflowId, compiledWorkflowHash);
    }
}