package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class FailThenSucceedTask implements WorkflowTask {
    private final int failuresBeforeSuccess;
    private final String failureMessage;
    private final String successMessage;
    private int attempt = 1;

    public FailThenSucceedTask(int failuresBeforeSuccess, String failureMessage, String successMessage) {
        if (failuresBeforeSuccess < 0) {
            throw new IllegalArgumentException("Failures before success cannot be negative");
        }

        this.failuresBeforeSuccess = failuresBeforeSuccess;
        this.failureMessage = failureMessage;
        this.successMessage = successMessage;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        if (attempt <= failuresBeforeSuccess) {
            attempt++;
            return TaskResult.failure(failureMessage);
        } else {
            System.out.println(successMessage);
            return TaskResult.success(null, successMessage);
        }
    }
}