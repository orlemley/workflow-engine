package engine.execution;

import java.util.Map;

public class TaskExecutionResult {
    private final String taskId;
    private final TaskStatus status;
    private final Map<String, Object> output;
    private final int attemptCount;
    private final Throwable error;
    private final String message;

    public TaskExecutionResult(String taskId, TaskStatus status, Map<String, Object> output, int attemptCount, Throwable error, String message) {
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
        this.error = error;
        this.message = message;
    }

    public static TaskExecutionResult success(String taskId, Map<String, Object> output, int attemptCount) {
        return new TaskExecutionResult(taskId, TaskStatus.SUCCEEDED, output, attemptCount, null, null);
    }

    public static TaskExecutionResult failure(String taskId, int attemptCount, Throwable error) {
        return new TaskExecutionResult(taskId, TaskStatus.FAILED, null, attemptCount, error, error.getMessage());
    }

    public static TaskExecutionResult skipped(String taskId, String skipMessage) {
        return new TaskExecutionResult(taskId, TaskStatus.SKIPPED, null, 0, null, skipMessage);
    }

    public static TaskExecutionResult cancelled(String taskId, int attemptCount, String cancelMessage) {
        return new TaskExecutionResult(taskId, TaskStatus.CANCELLED, null, attemptCount, null, cancelMessage);
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public Throwable getError() {
        return error;
    }

    public String getMessage() {
        return message;
    }
}