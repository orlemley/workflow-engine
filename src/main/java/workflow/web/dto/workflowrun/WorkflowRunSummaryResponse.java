package workflow.web.dto.workflowrun;

import workflow.engine.state.WorkflowRunStatus;

import java.time.Instant;

public class WorkflowRunSummaryResponse {
    public String workflowRunId;
    public String compiledWorkflowId;
    public WorkflowRunStatus workflowRunStatus;
    public Instant creationTime;
    public Instant startTime;
    public Instant completionTime;

    public WorkflowRunSummaryResponse(String workflowRunId, String compiledWorkflowId, WorkflowRunStatus workflowRunStatus, Instant creationTime, Instant startTime, Instant completionTime) {
        this.workflowRunId = workflowRunId;
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowRunStatus = workflowRunStatus;
        this.creationTime = creationTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
    }
}