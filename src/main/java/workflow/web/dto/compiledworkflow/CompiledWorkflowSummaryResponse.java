package workflow.web.dto.compiledworkflow;

import java.time.Instant;

public class CompiledWorkflowSummaryResponse {
    public String compiledWorkflowId;
    public String workflowId;
    public String workflowName;
    public Instant creationTime;

    public CompiledWorkflowSummaryResponse(String compiledWorkflowId, String workflowId, String workflowName, Instant creationTime) {
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.creationTime = creationTime;
    }
}