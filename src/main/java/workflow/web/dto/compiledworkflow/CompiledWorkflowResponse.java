package workflow.web.dto.compiledworkflow;

import workflow.web.dto.DependencyDto;

import java.time.Instant;
import java.util.List;

public class CompiledWorkflowResponse {
    public String compiledWorkflowId;
    public String workflowId;
    public String workflowName;
    public List<CompiledTaskSummaryDto> tasks;
    public List<DependencyDto> dependencies;
    public Instant creationTime;

    public CompiledWorkflowResponse(String compiledWorkflowId, String workflowId, String workflowName, List<CompiledTaskSummaryDto> tasks, List<DependencyDto> dependencies, Instant creationTime) {
        this.compiledWorkflowId = compiledWorkflowId;
        this.workflowId = workflowId;
        this.workflowName = workflowName;
        this.tasks = List.copyOf(tasks);
        this.dependencies = List.copyOf(dependencies);
        this.creationTime = creationTime;
    }
}