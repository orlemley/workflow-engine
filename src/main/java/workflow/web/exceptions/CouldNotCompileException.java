package workflow.web.exceptions;

public class CouldNotCompileException extends RuntimeException {
    public CouldNotCompileException(String workflowId, Throwable exception) {
        super("Workflow '" + workflowId + "' could not be compiled", exception);
    }
}