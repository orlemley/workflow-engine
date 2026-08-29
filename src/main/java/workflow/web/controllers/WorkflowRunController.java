package workflow.web.controllers;

import org.springframework.web.bind.annotation.*;
import workflow.web.dto.workflowrun.WorkflowRunResponse;
import workflow.web.dto.workflowrun.WorkflowRunSummaryResponse;
import workflow.web.services.WorkflowRunService;

import java.util.List;

@RestController
@RequestMapping("/api/workflow-runs")
public class WorkflowRunController {
    private final WorkflowRunService workflowRunService;

    public WorkflowRunController(WorkflowRunService workflowRunService) {
        this.workflowRunService = workflowRunService;
    }

    @PostMapping
    public WorkflowRunResponse startWorkflowRun(@RequestBody String compiledWorkflowId) {
        WorkflowRunResponse workflowRunResponse = workflowRunService.startWorkflowRun(compiledWorkflowId);

        return workflowRunResponse;
    }

    @GetMapping
    public List<WorkflowRunSummaryResponse> getWorkflowRuns() {
        List<WorkflowRunSummaryResponse> workflowRunSummaryResponses = workflowRunService.getWorkflowRuns();

        return workflowRunSummaryResponses;
    }

    @GetMapping("/{workflowRunId}")
    public WorkflowRunResponse getWorkflowRun(@PathVariable String workflowRunId) {
        WorkflowRunResponse workflowRunResponse = workflowRunService.getWorkflowRun(workflowRunId);

        return workflowRunResponse;
    }

    // Could be a PUT, but it is meant specifically for one action, and I dont want someone to be able to arbitrarily modify workflow runs
    @PostMapping("/{workflowRunId}/cancel")
    public WorkflowRunResponse cancelWorkflowRun(@PathVariable String workflowRunId, @RequestBody String cancellationReason) {
        WorkflowRunResponse workflowRunResponse = workflowRunService.cancelWorkflowRun(workflowRunId, cancellationReason);

        return workflowRunResponse;
    }
}