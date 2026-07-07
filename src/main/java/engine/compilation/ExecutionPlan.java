package engine.compilation;

import java.util.List;
import engine.workflow.Workflow;

public class ExecutionPlan {
    private final Workflow workflow;
    private final List<String> executionOrder;

    public ExecutionPlan(Workflow workflow, List<String> executionOrder) {
        if (workflow == null) {
            throw new IllegalArgumentException("Workflow cannot be null");
        }

        if (executionOrder == null) {
            throw new IllegalArgumentException("Execution order cannot be null");
        }

        this.workflow = workflow;
        this.executionOrder = List.copyOf(executionOrder);
    }

    public Workflow getWorkflow() {
        return workflow;
    }

    public List<String> getExecutionOrder() {
        return executionOrder;
    }
}