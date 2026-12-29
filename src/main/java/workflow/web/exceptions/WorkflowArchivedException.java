package workflow.web.exceptions;

public class WorkflowArchivedException extends RuntimeException {
    public WorkflowArchivedException(String workflowId) {
        super("Workflow '" + workflowId + "' is archived");
    }
}