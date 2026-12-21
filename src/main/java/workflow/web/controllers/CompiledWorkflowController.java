package workflow.web.controllers;

import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import org.springframework.web.bind.annotation.*;
import workflow.web.dto.compiledworkflow.CompiledWorkflowSummaryResponse;
import workflow.web.services.resources.CompiledWorkflowService;

import java.util.List;

@RestController
@RequestMapping("/api/compiled-workflows")
public class CompiledWorkflowController {
    private final CompiledWorkflowService compiledWorkflowService;

    public CompiledWorkflowController(CompiledWorkflowService compiledWorkflowService) {
        this.compiledWorkflowService = compiledWorkflowService;
    }

    @GetMapping("/{compiledWorkflowId}")
    public CompiledWorkflowResponse getCompiledWorkflow(@PathVariable String compiledWorkflowId) {
        return compiledWorkflowService.getCompiledWorkflow(compiledWorkflowId);
    }

    @GetMapping
    public List<CompiledWorkflowSummaryResponse> getCompiledWorkflows() {
        return compiledWorkflowService.getCompiledWorkflows();
    }
}