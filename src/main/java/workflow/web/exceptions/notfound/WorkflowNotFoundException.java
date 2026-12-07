package workflow.web.exceptions.notfound;

public class WorkflowNotFoundException extends RuntimeException {
    public WorkflowNotFoundException(String workflowId) {
        super("Workflow '" + workflowId + "' does not exist");
    }
}