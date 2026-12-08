package workflow.web.services;

import org.springframework.stereotype.Service;
import workflow.engine.WorkflowEngine;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.CompiledWorkflowSummary;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;
import workflow.web.dto.DependencyDto;
import workflow.web.dto.compiledworkflow.CompiledTaskSummaryDto;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import workflow.web.dto.compiledworkflow.CompiledWorkflowSummaryResponse;
import workflow.web.exceptions.notfound.CompiledWorkflowNotFoundException;
import workflow.web.mappers.CompiledWorkflowMapper;
import workflow.web.persistence.authorization.WorkflowPermission;

import java.util.*;

@Service
public class CompiledWorkflowService {
    private final WorkflowEngine workflowEngine;
    private final CompiledWorkflowMapper compiledWorkflowMapper;
    private final AuthorizationService authorizationService;

    public CompiledWorkflowService(WorkflowEngine workflowEngine, CompiledWorkflowMapper compiledWorkflowMapper, AuthorizationService authorizationService) {
        if (workflowEngine == null) {
            throw new IllegalArgumentException("Workflow engine cannot be null");
        }

        if (compiledWorkflowMapper == null) {
            throw new IllegalArgumentException("Compiled workflow mapper cannot be null");
        }

        if (authorizationService == null) {
            throw new IllegalArgumentException("Authorization service cannot be null");
        }

        this.workflowEngine = workflowEngine;
        this.compiledWorkflowMapper = compiledWorkflowMapper;
        this.authorizationService = authorizationService;
    }

    public CompiledWorkflowResponse getCompiledWorkflow(String compiledWorkflowId) {
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = workflowEngine.getCompiledWorkflow(compiledWorkflowId);

        if (compiledWorkflowSnapshot == null || !(authorizationService.currentUserHasWorkflowPermission(compiledWorkflowSnapshot.getWorkflowId(), WorkflowPermission.READ))) {
            throw new CompiledWorkflowNotFoundException(compiledWorkflowId);
        }

        return compiledWorkflowMapper.convertToCompiledWorkflowResponse(compiledWorkflowSnapshot);
    }

    public List<CompiledWorkflowSummaryResponse> getCompiledWorkflows() {
        Set<String> authorizedReadWorkflowIds = authorizationService.getCurrentUserAuthorizedWorkflowIds(WorkflowPermission.READ);
        Map<String, CompiledWorkflowSummary> compiledWorkflowSummaries = workflowEngine.getCompiledWorkflowSummariesByWorkflowIds(authorizedReadWorkflowIds);
        List<CompiledWorkflowSummaryResponse> compiledWorkflowSummaryResponses = new ArrayList<>();

        for (CompiledWorkflowSummary compiledWorkflowSummary : compiledWorkflowSummaries.values()) {
            CompiledWorkflowSummaryResponse compiledWorkflowSummaryResponse = new CompiledWorkflowSummaryResponse(compiledWorkflowSummary.getCompiledWorkflowId(), compiledWorkflowSummary.getWorkflowId(), compiledWorkflowSummary.getWorkflowName(), compiledWorkflowSummary.getCreationTime());

            compiledWorkflowSummaryResponses.add(compiledWorkflowSummaryResponse);
        }

        return compiledWorkflowSummaryResponses;
    }
}