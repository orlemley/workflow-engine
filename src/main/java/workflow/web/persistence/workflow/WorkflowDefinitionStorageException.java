package workflow.web.persistence.workflow;

public class WorkflowDefinitionStorageException extends RuntimeException {
    public WorkflowDefinitionStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}