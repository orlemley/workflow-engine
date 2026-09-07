package workflow.web.dto.workflow;

public class CompileWorkflowRequest {
    public long expectedVersion;

    public CompileWorkflowRequest(long expectedVersion) {
        this.expectedVersion = expectedVersion;
    }
}