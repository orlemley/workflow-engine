package workflow.engine.state.memory;

import java.util.Objects;

public class TaskRunKey {
    private final String workflowRunId;
    private final String taskId;

    public TaskRunKey(String workflowRunId, String taskId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof TaskRunKey)) {
            return false;
        }

        TaskRunKey taskRunKey = (TaskRunKey) object;

        return workflowRunId.equals(taskRunKey.getWorkflowRunId()) && taskId.equals(taskRunKey.getTaskId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(workflowRunId, taskId);
    }

    @Override
    public String toString() {
        return workflowRunId + ":" + taskId;
    }
}