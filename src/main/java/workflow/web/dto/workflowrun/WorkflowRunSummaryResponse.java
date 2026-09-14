package workflow.web.dto.workflowrun;

import workflow.engine.state.WorkflowRunStatus;

import java.time.Instant;

public class WorkflowRunSummaryResponse {
    public String workflowRunId;
    public String compiledWorkflowId;
    public String workflowId;
    public String workflowName;
    public WorkflowRunStatus workflowRunStatus;
    public Instant creationTime;
    public Instant startTime;
    public Instant completionTime;

    public WorkflowRunSummaryResponse(String workflowRunId, String compiledWorkflowId, String workflowId, String workflowName, WorkflowRunStatus workflowRunStatus, Instant creationTime, Instant startTime, Instant completionTime) {
        this.workflowRunId = workflowRunId;
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.workflowRunStatus = workflowRunStatus;
        this.creationTime = creationTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
    }
}