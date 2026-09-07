package workflow.web.controllers;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;
import workflow.web.dto.workflow.WorkflowResponse;
import workflow.web.exceptions.CouldNotCompileException;
import workflow.web.services.WorkflowService;

import java.util.List;

@RestController
@RequestMapping("/api/workflows")
public class WorkflowController {
    private final WorkflowService workflowService;

    public WorkflowController(WorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping
    public WorkflowResponse createWorkflow(@Valid @RequestBody CreateWorkflowRequest createWorkflowRequest) {
        WorkflowResponse workflowCreationResponse = workflowService.createWorkflow(createWorkflowRequest);

        return workflowCreationResponse;
    }

    @GetMapping
    public List<WorkflowResponse> getWorkflows() {
        return workflowService.getWorkflows();
    }

    @GetMapping("/{workflowId}")
    public WorkflowResponse getWorkflow(@PathVariable String workflowId) {
        return workflowService.getWorkflow(workflowId);
    }

    @PutMapping("/{workflowId}")
    public WorkflowResponse saveWorkflow(@PathVariable String workflowId, @Valid @RequestBody UpdateWorkflowRequest saveWorkflowRequest) {
        WorkflowResponse workflowSaveResponse = workflowService.saveWorkflow(workflowId, saveWorkflowRequest);

        return workflowSaveResponse;
    }

    @DeleteMapping("/{workflowId}")
    public boolean deleteWorkflow(@PathVariable String workflowId) {
        boolean workflowDeletionResult = workflowService.deleteWorkflow(workflowId);

        return workflowDeletionResult;
    }

    @PostMapping("/{workflowId}/compile")
    public CompiledWorkflowResponse compileWorkflow(@PathVariable String workflowId, @RequestBody long expectedVersion) {
        CompiledWorkflowResponse compiledWorkflowResponse = workflowService.compileWorkflow(workflowId, expectedVersion);

        return compiledWorkflowResponse;
    }
}