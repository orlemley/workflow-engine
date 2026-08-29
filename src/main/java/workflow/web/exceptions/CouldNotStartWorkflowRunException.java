package workflow.web.exceptions;

public class CouldNotStartWorkflowRunException extends RuntimeException {
    public CouldNotStartWorkflowRunException(String compiledWorkflowId) {
        super("Could not start a run for compiled workflow '" + compiledWorkflowId + "'");
    }
}