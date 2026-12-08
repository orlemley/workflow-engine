package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.engine.execution.TaskFailure;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.CompiledWorkflowSummary;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.web.dto.workflowrun.TaskFailureDto;
import workflow.web.dto.workflowrun.TaskRunResponse;
import workflow.web.dto.workflowrun.WorkflowRunResponse;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class WorkflowRunMapper {
    public WorkflowRunResponse convertToWorkflowRunResponse(WorkflowRunSnapshot workflowRunSnapshot, Map<String, TaskRunSnapshot> taskRunSnapshots, CompiledWorkflowSummary compiledWorkflowSummary) {
        if (workflowRunSnapshot == null) {
            throw new IllegalArgumentException("Workflow run snapshot cannot be null");
        }

        if (taskRunSnapshots == null) {
            throw new IllegalArgumentException("Task run snapshots cannot be null");
        }

        Map<String, TaskRunResponse> taskRunResponses = new LinkedHashMap<>();

        for (TaskRunSnapshot taskRunSnapshot : taskRunSnapshots.values()) {
            if (taskRunSnapshot == null) {
                throw new IllegalArgumentException("Task run snapshot cannot be null");
            }

            TaskFailure taskFailure = taskRunSnapshot.getLastFailure();
            TaskFailureDto taskFailureDto;

            if (taskFailure == null) {
                taskFailureDto = null;
            } else {
                Map<String, Object> taskFailureDetails = taskFailure.getDetails();

                if (taskFailureDetails == null) {
                    taskFailureDetails = Map.of();
                }

                taskFailureDto = new TaskFailureDto(
                        taskFailure.getType(),
                        taskFailure.getPhase(),
                        taskFailure.getRetryability(),
                        taskFailure.getCode(),
                        taskFailure.getMessage(),
                        taskFailure.getExceptionType(),
                        taskFailureDetails
                );
            }

            TaskRunResponse taskRunResponse = new TaskRunResponse(
                    taskRunSnapshot.getTaskId(),
                    taskRunSnapshot.getTaskRunStatus(),
                    taskRunSnapshot.getOutput(),
                    taskFailureDto,
                    taskRunSnapshot.getCreationTime(),
                    taskRunSnapshot.getReadyTime(),
                    taskRunSnapshot.getStartTime(),
                    taskRunSnapshot.getCompletionTime()
            );

            taskRunResponses.put(taskRunSnapshot.getTaskId(), taskRunResponse);
        }

        return new WorkflowRunResponse(
                workflowRunSnapshot.getWorkflowRunId(),
                workflowRunSnapshot.getCompiledWorkflowId(),
                compiledWorkflowSummary.getWorkflowId(),
                compiledWorkflowSummary.getWorkflowName(),
                workflowRunSnapshot.getWorkflowRunStatus(),
                workflowRunSnapshot.getCreationTime(),
                workflowRunSnapshot.getStartTime(),
                workflowRunSnapshot.getCompletionTime(),
                workflowRunSnapshot.getCancellationReason(),
                taskRunResponses
        );
    }
}