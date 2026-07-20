package engine.execution;

public class TaskExecutionContext {
    private final String taskId;
    private final int attempt;

    public TaskExecutionContext(String taskId, int attempt) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (attempt < 1) {
            throw new IllegalArgumentException("Attempt cannot be less than 1");
        }

        this.taskId = taskId;
        this.attempt = attempt;
    }

    public String getTaskId() {
        return taskId;
    }

    public int getAttempt() {
        return attempt;
    }
}