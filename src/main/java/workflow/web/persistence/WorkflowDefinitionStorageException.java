package workflow.web.persistence;

public class WorkflowDefinitionStorageException extends RuntimeException {
    public WorkflowDefinitionStorageException(String message, Throwable exception) {
        super(message, exception);
    }
}