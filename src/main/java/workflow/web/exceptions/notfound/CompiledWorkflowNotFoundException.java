package workflow.web.exceptions.notfound;

public class CompiledWorkflowNotFoundException extends RuntimeException {
    public CompiledWorkflowNotFoundException(String compiledWorkflowId) {
        super("Compiled workflow '" + compiledWorkflowId + "' does not exist");
    }
}