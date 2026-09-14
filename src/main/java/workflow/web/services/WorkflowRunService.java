package workflow.web.services;

import org.springframework.stereotype.Service;
import workflow.engine.WorkflowEngine;
import workflow.engine.WorkflowRunOperationResult;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.web.dto.workflowrun.WorkflowRunResponse;
import workflow.web.dto.workflowrun.WorkflowRunSummaryResponse;
import workflow.web.exceptions.CouldNotStartWorkflowRunException;
import workflow.web.exceptions.WorkflowRunMissingCompiledWorkflowException;
import workflow.web.mappers.WorkflowRunMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class WorkflowRunService {
    private final WorkflowEngine workflowEngine;
    private final WorkflowRunMapper workflowRunMapper;

    public WorkflowRunService(WorkflowEngine workflowEngine, WorkflowRunMapper workflowRunMapper) {
        if (workflowEngine == null) {
            throw new IllegalArgumentException("Workflow engine cannot be null");
        }

        if (workflowRunMapper == null) {
            throw new IllegalArgumentException("Workflow run mapper cannot be null");
        }

        this.workflowEngine = workflowEngine;
        this.workflowRunMapper = workflowRunMapper;
    }

    public WorkflowRunResponse startWorkflowRun(String compiledWorkflowId) {
        WorkflowRunOperationResult workflowRunOperationResult;

        try {
            workflowRunOperationResult = workflowEngine.startStoredCompiledWorkflow(compiledWorkflowId);
        } catch (Exception exception) {
            throw new CouldNotStartWorkflowRunException(compiledWorkflowId);
        }

        WorkflowRunSnapshot workflowRunSnapshot = workflowRunOperationResult.getWorkflowRunSnapshot();

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = workflowEngine.getCompiledWorkflow(workflowRunSnapshot.getCompiledWorkflowId());

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), compiledWorkflowSnapshot);
    }

    public List<WorkflowRunSummaryResponse> getWorkflowRuns() {
        Map<String, WorkflowRunSnapshot> workflowRunSnapshots = workflowEngine.getRuns();
        Map<String, CompiledWorkflowSnapshot> compiledWorkflowSnapshots = workflowEngine.getCompiledWorkflows();
        List<WorkflowRunSummaryResponse> workflowRunSummaryResponses = new ArrayList<>();

        for (WorkflowRunSnapshot workflowRunSnapshot : workflowRunSnapshots.values()) {
            String compiledWorkflowId = workflowRunSnapshot.getCompiledWorkflowId();

            CompiledWorkflowSnapshot compiledWorkflowSnapshot = compiledWorkflowSnapshots.get(compiledWorkflowId);

            if (compiledWorkflowSnapshot == null) {
                throw new WorkflowRunMissingCompiledWorkflowException(workflowRunSnapshot.getWorkflowRunId(), compiledWorkflowId);
            }

            WorkflowRunSummaryResponse workflowRunSummaryResponse = new WorkflowRunSummaryResponse(
                    workflowRunSnapshot.getWorkflowRunId(),
                    workflowRunSnapshot.getCompiledWorkflowId(),
                    compiledWorkflowSnapshot.getWorkflowId(),
                    compiledWorkflowSnapshot.getWorkflowName(),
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

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = workflowEngine.getCompiledWorkflow(workflowRunSnapshot.getCompiledWorkflowId());

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), compiledWorkflowSnapshot);
    }

    public WorkflowRunResponse cancelWorkflowRun(String workflowRunId, String cancellationReason) {
        WorkflowRunOperationResult workflowRunOperationResult = workflowEngine.cancelWorkflowRunAndGetFullResult(workflowRunId, cancellationReason);

        WorkflowRunSnapshot workflowRunSnapshot = workflowRunOperationResult.getWorkflowRunSnapshot();

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = workflowEngine.getCompiledWorkflow(workflowRunSnapshot.getCompiledWorkflowId());

        return workflowRunMapper.convertToWorkflowRunResponse(workflowRunOperationResult.getWorkflowRunSnapshot(), workflowRunOperationResult.getTaskRunSnapshots(), compiledWorkflowSnapshot);
    }
}