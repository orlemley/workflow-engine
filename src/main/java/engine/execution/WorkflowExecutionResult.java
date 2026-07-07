package engine.execution;

import java.util.List;

public class WorkflowExecutionResult {
    private final String workflowId;
    private final WorkflowStatus status;
    private final List<TaskExecutionResult> taskResults;

    public WorkflowExecutionResult(String workflowId, WorkflowStatus status, List<TaskExecutionResult> taskResults) {
        this.workflowId = workflowId;
        this.status = status;
        this.taskResults = List.copyOf(taskResults);
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public WorkflowStatus getStatus() {
        return status;
    }

    public List<TaskExecutionResult> getTaskResults() {
        return taskResults;
    }

    public boolean isSuccess() {
        return status == WorkflowStatus.SUCCESS;
    }
}