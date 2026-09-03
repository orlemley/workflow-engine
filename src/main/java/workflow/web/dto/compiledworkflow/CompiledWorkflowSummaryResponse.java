package workflow.web.dto.compiledworkflow;

import java.time.Instant;

public class CompiledWorkflowSummaryResponse {
    public String compiledWorkflowId;
    public String workflowId;
    public Instant creationTime;

    public CompiledWorkflowSummaryResponse(String compiledWorkflowId, String workflowId, Instant creationTime) {
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.creationTime = creationTime;
    }
}