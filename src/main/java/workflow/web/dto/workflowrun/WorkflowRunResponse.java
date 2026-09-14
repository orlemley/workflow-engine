package workflow.web.dto.workflowrun;

import workflow.engine.state.WorkflowRunStatus;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class WorkflowRunResponse {
    public String workflowRunId;
    public String compiledWorkflowId;
    public String workflowId;
    public String workflowName;
    public WorkflowRunStatus workflowRunStatus;
    public Instant creationTime;
    public Instant startTime;
    public Instant completionTime;
    public String cancellationReason;
    public Map<String, TaskRunResponse> tasks;

    public WorkflowRunResponse(String workflowRunId, String compiledWorkflowId, String workflowId, String workflowName, WorkflowRunStatus workflowRunStatus, Instant creationTime, Instant startTime, Instant completionTime, String cancellationReason, Map<String, TaskRunResponse> tasks) {
        this.workflowRunId = workflowRunId;
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.workflowRunStatus = workflowRunStatus;
        this.creationTime = creationTime;
        this.startTime = startTime;
        this.completionTime = completionTime;
        this.cancellationReason = cancellationReason;
        this.tasks = Collections.unmodifiableMap(new LinkedHashMap<>(tasks));
    }
}