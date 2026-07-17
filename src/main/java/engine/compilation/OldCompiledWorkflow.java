package engine.compilation;

import java.util.List;
import engine.workflow.WorkflowDefinition;

public class OldCompiledWorkflow {
    private final WorkflowDefinition workflowDefinition;
    private final List<String> executionOrder;

    public OldCompiledWorkflow(WorkflowDefinition workflowDefinition, List<String> executionOrder) {
        if (workflowDefinition == null) {
            throw new IllegalArgumentException("Workflow cannot be null");
        }

        if (executionOrder == null) {
            throw new IllegalArgumentException("Execution order cannot be null");
        }

        this.workflowDefinition = workflowDefinition;
        this.executionOrder = List.copyOf(executionOrder);
    }

    public WorkflowDefinition getWorkflow() {
        return workflowDefinition;
    }

    public List<String> getExecutionOrder() {
        return executionOrder;
    }
}