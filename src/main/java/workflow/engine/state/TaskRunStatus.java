package workflow.engine.state;

import workflow.engine.execution.TaskStatus;

public enum TaskRunStatus {
    PENDING,
    READY,
    RUNNING,
    RETRY_WAIT,
    SUCCEEDED,
    FAILED,
    SKIPPED,
    CANCELLED,
    REQUIRES_ATTENTION;

    public boolean isTerminal() {
        switch (this) {
            case SUCCEEDED, FAILED, SKIPPED, CANCELLED, REQUIRES_ATTENTION:
                return true;
            default:
                return false;
        }
    }

    public static TaskRunStatus from(TaskStatus taskStatus) {
        if (taskStatus == null) {
            throw new IllegalArgumentException("Task status cannot be null");
        }

        switch (taskStatus) {
            case SUCCEEDED:
                return TaskRunStatus.SUCCEEDED;
            case FAILED:
                return TaskRunStatus.FAILED;
            case SKIPPED:
                return TaskRunStatus.SKIPPED;
            case CANCELLED:
                return TaskRunStatus.CANCELLED;
            default:
                throw new IllegalArgumentException("Unknown task status value: " + taskStatus);
        }
    }
}