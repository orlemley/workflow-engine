package workflow.web.controllers;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import workflow.web.dto.workflow.*;
import workflow.web.persistence.authorization.WorkflowRole;
import workflow.web.services.resources.WorkflowService;

import java.util.List;
import java.util.UUID;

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

    @PutMapping("/{workflowId}/user-roles")
    public boolean updateUserWorkflowRoles(@PathVariable String workflowId, @RequestBody UpdateUserWorkflowRolesRequest updateUserWorkflowRolesRequest) {
        return workflowService.updateUserWorkflowRoles(workflowId, updateUserWorkflowRolesRequest);
    }

    @GetMapping
    public List<WorkflowSummaryResponse> getWorkflows() {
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
    public CompiledWorkflowResponse compileWorkflow(@PathVariable String workflowId, @RequestBody CompileWorkflowRequest compileWorkflowRequest) {
        CompiledWorkflowResponse compiledWorkflowResponse = workflowService.compileWorkflow(workflowId, compileWorkflowRequest.expectedVersion);

        return compiledWorkflowResponse;
    }

    @GetMapping("/{workflowId}/user-roles")
    public List<UserWorkflowRolesResponse> getWorkflowRoles(@PathVariable String workflowId) {
        return workflowService.getWorkflowRoles(workflowId);
    }

    @GetMapping("/{workflowId}/user-roles/{user-id}")
    public List<WorkflowRole> getWorkflowRolesForUser(@PathVariable String workflowId, @PathVariable UUID userId) {
        return workflowService.getWorkflowRolesForUser(workflowId, userId);
    }
}