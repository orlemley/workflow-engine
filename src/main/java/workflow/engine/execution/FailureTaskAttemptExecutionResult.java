package workflow.engine.execution;

public class FailureTaskAttemptExecutionResult implements TaskAttemptExecutionResult{
    private final TaskFailure taskFailure;

    public FailureTaskAttemptExecutionResult(TaskFailure taskFailure) {
        if (taskFailure == null) {
            throw new IllegalArgumentException("Task failure cannot be null");
        }

        this.taskFailure = taskFailure;
    }

    public TaskFailure getTaskFailure() {
        return taskFailure;
    }
}