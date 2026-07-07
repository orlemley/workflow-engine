package engine.compilation;

import java.util.List;
import engine.validation.WorkflowValidator;
import engine.graph.TopologicalSorter;
import engine.workflow.Workflow;

public class WorkflowCompiler {
    private final WorkflowValidator validator;
    private final TopologicalSorter topologicalSorter;

    public WorkflowCompiler(WorkflowValidator validator, TopologicalSorter topologicalSorter) {
        this.validator = validator;
        this.topologicalSorter = topologicalSorter;
    }

    public ExecutionPlan createPlan(Workflow workflow) {
        validator.validate(workflow);
        List<String> executionOrder = topologicalSorter.sort(workflow);
        return new ExecutionPlan(workflow, executionOrder);
    }
}