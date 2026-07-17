package engine.compilation;

import java.util.List;
import engine.validation.WorkflowValidator;
import engine.graph.TopologicalSorter;
import engine.workflow.WorkflowDefinition;

public class OldWorkflowCompiler {
    private final WorkflowValidator validator;
    private final TopologicalSorter topologicalSorter;

    public OldWorkflowCompiler(WorkflowValidator validator, TopologicalSorter topologicalSorter) {
        this.validator = validator;
        this.topologicalSorter = topologicalSorter;
    }

    public OldCompiledWorkflow createPlan(WorkflowDefinition workflowDefinition) {
        validator.validate(workflowDefinition);
        List<String> executionOrder = topologicalSorter.sort(workflowDefinition);
        return new OldCompiledWorkflow(workflowDefinition, executionOrder);
    }
}