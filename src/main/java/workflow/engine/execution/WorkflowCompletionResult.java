package workflow.engine.execution;

import workflow.engine.state.WorkflowRunSnapshot;

public class WorkflowCompletionResult {
    private final WorkflowRunSnapshot workflowRunSnapshot;
    private final WorkflowCompletionStatus workflowCompletionStatus;

    public WorkflowCompletionResult(WorkflowRunSnapshot workflowRunSnapshot, WorkflowCompletionStatus workflowCompletionStatus) {
        if (workflowRunSnapshot == null && workflowCompletionStatus == WorkflowCompletionStatus.COMPLETED) {
            throw new IllegalArgumentException("Workflow run snapshot cannot be null when workflow completion status is COMPLETED");
        }

        if (workflowRunSnapshot == null && workflowCompletionStatus == WorkflowCompletionStatus.NOT_READY) {
            throw new IllegalArgumentException("Workflow run snapshot cannot be null when workflow completion status is NOT_READY");
        }

        if (workflowCompletionStatus == null) {
            throw new IllegalArgumentException("Workflow completion status cannot be null");
        }

        this.workflowRunSnapshot = workflowRunSnapshot;
        this.workflowCompletionStatus = workflowCompletionStatus;
    }

    public static WorkflowCompletionResult completed(WorkflowRunSnapshot workflowRunSnapshot) {
        return new WorkflowCompletionResult(workflowRunSnapshot, WorkflowCompletionStatus.COMPLETED);
    }

    public static WorkflowCompletionResult conflict() {
        return new WorkflowCompletionResult(null, WorkflowCompletionStatus.CONFLICT);
    }

    public static WorkflowCompletionResult notReady(WorkflowRunSnapshot workflowRunSnapshot) {
        return new WorkflowCompletionResult(workflowRunSnapshot, WorkflowCompletionStatus.NOT_READY);
    }

    public WorkflowRunSnapshot getWorkflowRunSnapshot() {
        return workflowRunSnapshot;
    }

    public WorkflowCompletionStatus getWorkflowCompletionStatus() {
        return workflowCompletionStatus;
    }
}