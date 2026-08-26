package workflow.engine.execution;

public class TaskExecutionContext {
    private final String workflowRunId;
    private final String taskId;
    private final String attemptId;
    private final int attemptNumber;
    private final String idempotencyKey;

    public TaskExecutionContext(String workflowRunId, String taskId, String attemptId, int attemptNumber, String idempotencyKey) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (attemptId == null || attemptId.isBlank()) {
            throw new IllegalArgumentException("Attempt id cannot be null or blank");
        }

        if (attemptNumber < 1) {
            throw new IllegalArgumentException("Attempt cannot be less than 1");
        }

        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency key cannot be null or blank");
        }

        this.workflowRunId = workflowRunId;
        this.taskId = taskId;
        this.attemptId = attemptId;
        this.attemptNumber = attemptNumber;
        this.idempotencyKey = idempotencyKey;
    }

    public String getWorkflowRunId() {
        return workflowRunId;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getAttemptId() {
        return attemptId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }
}