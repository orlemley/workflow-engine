package workflow.web.exceptions;

public class WorkflowRunMissingCompiledWorkflowException extends RuntimeException {
    public WorkflowRunMissingCompiledWorkflowException(String workflowRunId, String compiledWorkflowId) {
        super("Compiled workflow '" + compiledWorkflowId + "' associated with workflow run '" + workflowRunId + "' does not exist");
    }
}