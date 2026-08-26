package workflow.engine.state;

public class ExpiredAttemptResult {
    private final String compiledWorkflowId;
    private final TaskRunSnapshot taskRunSnapshot;
    private final TaskAttemptSnapshot taskAttemptSnapshot;

    public ExpiredAttemptResult(String compiledWorkflowId, TaskRunSnapshot taskRunSnapshot, TaskAttemptSnapshot taskAttemptSnapshot) {
        if (compiledWorkflowId == null || compiledWorkflowId.isBlank()) {
            throw new IllegalArgumentException("Compiled workflow id cannot be null or blank");
        }

        if (taskRunSnapshot == null) {
            throw new IllegalArgumentException("Task run snapshot cannot be null");
        }

        if (taskAttemptSnapshot == null) {
            throw new IllegalArgumentException("Task attempt snapshot cannot be null");
        }

        this.compiledWorkflowId = compiledWorkflowId;
        this.taskRunSnapshot = taskRunSnapshot;
        this.taskAttemptSnapshot = taskAttemptSnapshot;
    }

    public String getCompiledWorkflowId() {
        return compiledWorkflowId;
    }

    public TaskRunSnapshot getTaskRunSnapshot() {
        return taskRunSnapshot;
    }

    public TaskAttemptSnapshot getTaskAttemptSnapshot() {
        return taskAttemptSnapshot;
    }
}