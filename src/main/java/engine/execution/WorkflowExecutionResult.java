package engine.execution;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import engine.state.WorkflowState;

public class WorkflowExecutionResult {
    private final String workflowId;
    private final WorkflowStatus workflowStatus;
    private final Map<String, TaskExecutionResult> taskExecutionResults;

    public WorkflowExecutionResult(String workflowId, WorkflowStatus workflowStatus, Map<String, TaskExecutionResult> taskExecutionResults) {
        this.workflowId = workflowId;
        this.workflowStatus = workflowStatus;
        this.taskExecutionResults = Collections.unmodifiableMap(new LinkedHashMap<>(taskExecutionResults));
    }

    public static WorkflowExecutionResult from(String workflowId, WorkflowState finalWorkflowState) {
        Map<String, TaskExecutionResult> taskExecutionResults = finalWorkflowState.getResults();

        boolean cancelled = false;
        boolean failed = false;

        for (Map.Entry<String, TaskExecutionResult> entry : taskExecutionResults.entrySet()) {
            TaskStatus taskStatus = entry.getValue().getStatus();

            if (taskStatus == TaskStatus.CANCELLED) {
                cancelled = true;
            }

            if (taskStatus == TaskStatus.FAILED) {
                failed = true;
            }
        }

        if (cancelled) {
            return new WorkflowExecutionResult(workflowId, WorkflowStatus.CANCELLED, taskExecutionResults);
        } else if (failed) {
            return new WorkflowExecutionResult(workflowId, WorkflowStatus.FAILED, taskExecutionResults);
        } else {
            return new WorkflowExecutionResult(workflowId, WorkflowStatus.SUCCEEDED, taskExecutionResults);
        }
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public WorkflowStatus getWorkflowStatus() {
        return workflowStatus;
    }

    public Map<String, TaskExecutionResult> getTaskExecutionResults() {
        return taskExecutionResults;
    }

    public boolean isSuccess() {
        return workflowStatus == WorkflowStatus.SUCCEEDED;
    }
}