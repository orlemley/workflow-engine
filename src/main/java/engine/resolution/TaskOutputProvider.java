package engine.resolution;

import java.util.Map;
import engine.state.ExecutionStateManager;
import engine.state.TaskRunSnapshot;
import engine.state.TaskRunStatus;

public class TaskOutputProvider {
    private final String workflowRunId;
    private final ExecutionStateManager stateManager;

    public TaskOutputProvider(String workflowRunId, ExecutionStateManager stateManager) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        this.workflowRunId = workflowRunId;
        this.stateManager = stateManager;
    }

    public Map<String, Object> getOutput(String taskId) {
        TaskRunSnapshot taskRunSnapshot = stateManager.getTaskRun(workflowRunId, taskId);

        if (taskRunSnapshot.getTaskRunStatus() != TaskRunStatus.SUCCEEDED) {
            throw new IllegalStateException("Referenced task did not succeed: " + taskId);
        }

        return taskRunSnapshot.getOutput();
    }
}