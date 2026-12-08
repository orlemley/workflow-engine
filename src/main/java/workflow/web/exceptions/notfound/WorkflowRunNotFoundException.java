package workflow.web.exceptions.notfound;

public class WorkflowRunNotFoundException extends RuntimeException {
    public WorkflowRunNotFoundException(String workflowRunId) {
        super("Workflow run '" + workflowRunId + "' does not exist");
    }
}