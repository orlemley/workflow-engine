package engine.state;

import engine.execution.TaskStatus;

public enum TaskState {
    PENDING,
    READY,
    RUNNING,
    SUCCEEDED,
    FAILED,
    SKIPPED,
    CANCELLED;

    public static TaskState from(TaskStatus taskStatus) {
        if (taskStatus == null) {
            throw new IllegalArgumentException("Task status cannot be null");
        }

        switch(taskStatus) {
            case SUCCEEDED:
                return TaskState.SUCCEEDED;
            case FAILED:
                return TaskState.FAILED;
            case SKIPPED:
                return TaskState.SKIPPED;
            case CANCELLED:
                return TaskState.CANCELLED;
            default:
                throw new IllegalArgumentException("Unknown task status value: " + taskStatus);
        }
    }
}