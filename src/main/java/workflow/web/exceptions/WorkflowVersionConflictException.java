package workflow.web.exceptions;

public class WorkflowVersionConflictException extends RuntimeException {
    public WorkflowVersionConflictException(String workflowId, long expectedVersion) {
        super("Workflow '" + workflowId + "' could not be updated at version " + expectedVersion);
    }
}