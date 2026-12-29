package workflow.web.services.resources;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import workflow.engine.WorkflowEngine;
import workflow.engine.WorkflowRunOperationResult;
import workflow.engine.state.CompiledWorkflowSummary;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.web.dto.workflowrun.WorkflowRunResponse;
import workflow.web.dto.workflowrun.WorkflowRunSummaryResponse;
import workflow.web.exceptions.AuthorizationDeclinedException;
import workflow.web.exceptions.CouldNotStartWorkflowRunException;
import workflow.web.exceptions.WorkflowArchivedException;
import workflow.web.exceptions.WorkflowRunMissingCompiledWorkflowException;
import workflow.web.exceptions.notfound.CompiledWorkflowNotFoundException;
import workflow.web.exceptions.notfound.WorkflowNotFoundException;
import workflow.web.exceptions.notfound.WorkflowRunNotFoundException;
import workflow.web.mappers.WorkflowRunMapper;
import workflow.web.persistence.authorization.WorkflowPermission;
import workflow.web.persistence.workflow.StoredWorkflowDefinition;
import workflow.web.persistence.workflow.WorkflowDefinitionRepository;
import workflow.web.services.users.AuthorizationService;

import java.util.*;

@Service
public class WorkflowRunService {
    private final WorkflowEngine workflowEngine;
    private final WorkflowRunMapper workflowRunMapper;
    private final AuthorizationService authorizationService;
    private final WorkflowDefinitionRepository workflowDefinitionRepository;

    public WorkflowRunService(WorkflowEngine workflowEngine, WorkflowRunMapper workflowRunMapper, AuthorizationService authorizationService, WorkflowDefinitionRepository workflowDefinitionRepository) {
        if (workflowEngine == null) {
            throw new IllegalArgumentException("Workflow engine cannot be null");
        }

        if (workflowRunMapper == null) {
            throw new IllegalArgumentException("Workflow run mapper cannot be null");
        }

        if (authorizationService == null) {
            throw new IllegalArgumentException("Authorization service cannot be null");
        }

        if (workflowDefinitionRepository == null) {
            throw new IllegalArgumentException("workflow definition repository cannot be null");
        }

        this.workflowEngine = workflowEngine;
        this.workflowRunMapper = workflowRunMapper;
        this.authorizationService = authorizationService;
        this.workflowDefinitionRepository = workflowDefinitionRepository;
    }

    @Transactional
    public WorkflowRunResponse startWorkflowRun(String compiledWorkflowId) {
        CompiledWorkflowSummary compiledWorkflowSummary = workflowEngine.getCompiledWorkflowSummary(compiledWorkflowId);

        if (compiledWorkflowSummary == null) {
            throw new CompiledWorkflowNotFoundException(compiledWorkflowId);
        }

        String workflowId = compiledWorkflowSummary.getWorkflowId();

        StoredWorkflowDefinition storedWorkflowDefinition = workflowDefinitionRepository.findWorkflowDefinitionForUpdate(workflowId).orElseThrow(() -> new WorkflowNotFoundException(workflowId));

        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.EXECUTE) && authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ_RUNS))) {
            if (authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ)) {
                throw new AuthorizationDeclinedException("User does not have permission to start this workflow");
            } else {
                throw new CompiledWorkflowNotFoundException(compiledWorkflowId);
            }
        }

        if (storedWorkflowDefinition.getArchiveTime() != null) {
            throw new WorkflowArchivedException(workflowId);
        }

        WorkflowRunOperationResult workflowRunOperationResult;

        try {
            workflowRunOperationResult = workflowEngine.startStoredCompiledWorkflow(compiledWorkflowId);
        } catch (Exception exception) {
            throw new CouldNotStartWorkflowRunException(compiledWorkflowId);
        }

        WorkflowRunSnapshot workflowRunSnapshot = workflowRunOperationResult.getWorkflowRunSnapshot();

        CompiledWorkflowSummary startedRunCompiledWorkflowSummary = workflowEngine.getCompiledWorkflowSummary(workflowRunSnapshot.getCompiledWorkflowId());

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), startedRunCompiledWorkflowSummary);
    }

    public List<WorkflowRunSummaryResponse> getWorkflowRuns() {
        // I am allowing the workflow id and workflow name from the compiled workflows to only require READ_RUNS here for now
        Set<String> authorizedReadRunsWorkflowIds = authorizationService.getCurrentUserAuthorizedWorkflowIds(WorkflowPermission.READ_RUNS);
        Map<String, WorkflowRunSnapshot> workflowRunSnapshots = workflowEngine.getRunsByWorkflowIds(authorizedReadRunsWorkflowIds);
        Map<String, CompiledWorkflowSummary> compiledWorkflowSummaries = workflowEngine.getCompiledWorkflowSummariesByWorkflowIds(authorizedReadRunsWorkflowIds);
        List<WorkflowRunSummaryResponse> workflowRunSummaryResponses = new ArrayList<>();

        for (WorkflowRunSnapshot workflowRunSnapshot : workflowRunSnapshots.values()) {
            String compiledWorkflowId = workflowRunSnapshot.getCompiledWorkflowId();

            CompiledWorkflowSummary compiledWorkflowSummary = compiledWorkflowSummaries.get(compiledWorkflowId);

            if (compiledWorkflowSummary == null) {
                throw new WorkflowRunMissingCompiledWorkflowException(workflowRunSnapshot.getWorkflowRunId(), compiledWorkflowId);
            }

            WorkflowRunSummaryResponse workflowRunSummaryResponse = new WorkflowRunSummaryResponse(
                    workflowRunSnapshot.getWorkflowRunId(),
                    workflowRunSnapshot.getCompiledWorkflowId(),
                    compiledWorkflowSummary.getWorkflowId(),
                    compiledWorkflowSummary.getWorkflowName(),
                    workflowRunSnapshot.getWorkflowRunStatus(),
                    workflowRunSnapshot.getCreationTime(),
                    workflowRunSnapshot.getStartTime(),
                    workflowRunSnapshot.getCompletionTime()
            );

            workflowRunSummaryResponses.add(workflowRunSummaryResponse);
        }

        return workflowRunSummaryResponses;
    }

    public WorkflowRunResponse getWorkflowRun(String workflowRunId) {
        WorkflowRunOperationResult workflowRunOperationResult = workflowEngine.getWorkflowRunAndTaskRuns(workflowRunId);

        WorkflowRunSnapshot workflowRunSnapshot = workflowRunOperationResult.getWorkflowRunSnapshot();

        if (workflowRunSnapshot == null) {
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        String compiledWorkflowId = workflowRunSnapshot.getCompiledWorkflowId();
        CompiledWorkflowSummary compiledWorkflowSummary = workflowEngine.getCompiledWorkflowSummary(compiledWorkflowId);

        if (compiledWorkflowSummary == null) {
            // We haven't been able to establish any permissions yet, so we have to throw this instead of the missing compiled workflow exception
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        if (!(authorizationService.currentUserHasWorkflowPermission(compiledWorkflowSummary.getWorkflowId(), WorkflowPermission.READ_RUNS))) {
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), compiledWorkflowSummary);
    }

    public WorkflowRunResponse cancelWorkflowRun(String workflowRunId, String cancellationReason) {
        WorkflowRunSnapshot workflowRunSnapshot = workflowEngine.getRun(workflowRunId);

        if (workflowRunSnapshot == null) {
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        String compiledWorkflowId = workflowRunSnapshot.getCompiledWorkflowId();
        CompiledWorkflowSummary compiledWorkflowSummary = workflowEngine.getCompiledWorkflowSummary(compiledWorkflowId);

        if (compiledWorkflowSummary == null) {
            // We haven't been able to establish any permissions yet, so we have to throw this instead of the missing compiled workflow exception
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        String workflowId = compiledWorkflowSummary.getWorkflowId();

        if (!(authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.CANCEL_RUNS) && authorizationService.currentUserHasWorkflowPermission(workflowId, WorkflowPermission.READ_RUNS))) {
            throw new WorkflowRunNotFoundException(workflowRunId);
        }

        WorkflowRunOperationResult workflowRunOperationResult = workflowEngine.cancelWorkflowRunAndGetFullResult(workflowRunId, cancellationReason);

        WorkflowRunSnapshot cancelledWorkflowRunSnapshot = workflowRunOperationResult.getWorkflowRunSnapshot();

        CompiledWorkflowSummary cancelledRunCompiledWorkflowSummary = workflowEngine.getCompiledWorkflowSummary(cancelledWorkflowRunSnapshot.getCompiledWorkflowId());

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), cancelledRunCompiledWorkflowSummary);
    }
}