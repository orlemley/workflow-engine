package engine.execution;

import engine.task.TaskResult;

public class TaskExecutionResult {
    private final String taskId;
    private final TaskStatus status;
    private final Object output;
    private final int attemptCount;
    private final String errorMessage;

    public TaskExecutionResult(String taskId, TaskStatus status, Object output, int attemptCount, String errorMessage) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task id cannot be null");
        }

        if (status == null) {
            throw new IllegalArgumentException("Status cannot be null");
        }

        this.taskId = taskId;
        this.status = status;
        this.output = output;
        this.attemptCount = attemptCount;
        this.errorMessage = errorMessage;
    }

    public static TaskExecutionResult success(String taskId, Object output, int attemptCount) {
        return new TaskExecutionResult(taskId, TaskStatus.SUCCESS, output, attemptCount, null);
    }

    public static TaskExecutionResult failed(String taskId, int attemptCount, String errorMessage) {
        return new TaskExecutionResult(taskId, TaskStatus.FAILED, null, attemptCount, errorMessage);
    }

    public static TaskExecutionResult skipped(String taskId, String skipMessage) {
        return new TaskExecutionResult(taskId, TaskStatus.SKIPPED, null, 0, skipMessage);
    }

    public static TaskExecutionResult cancelled(String taskId, int attemptCount, String cancelMessage) {
        return new TaskExecutionResult(taskId, TaskStatus.CANCELLED, null, attemptCount, cancelMessage);
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Object getOutput() {
        return output;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}