package engine.execution;

import engine.task.TaskResult;
import engine.task.WorkflowTask;
import engine.task.TaskContext;
import engine.policy.RetryPolicy;

public class OldTaskExecutor {
    public TaskExecutionResult execute(String taskId, WorkflowTask task, TaskContext context, RetryPolicy retryPolicy) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task id cannot be null");
        }

        if (task == null) {
            throw new IllegalArgumentException("Task cannot be null");
        }

        if (context == null) {
            throw new IllegalArgumentException("Context cannot be null");
        }

        retryPolicy = retryPolicy == null ? RetryPolicy.none() : retryPolicy;

        for (int attempt = 1; attempt <= retryPolicy.getMaxAttempts(); attempt++) {
            try {
                TaskResult taskResult = task.execute(context);

                if (taskResult.isSuccess()) {
                    return TaskExecutionResult.success(taskId, taskResult.getOutput(), attempt);
                }

                if (attempt == retryPolicy.getMaxAttempts()) {
                    return TaskExecutionResult.failure(taskId, attempt, taskResult.getMessage());
                }
            } catch (Exception exception) {
                if (attempt == retryPolicy.getMaxAttempts()) {
                    return TaskExecutionResult.failure(taskId, attempt,"Task threw an exception: " + exception.getMessage());
                }
            }

            System.out.println("Task '" + taskId + "' failure on attempt " + attempt + ". Retrying...");
            boolean sleepCompleted = sleepBeforeRetry(retryPolicy, attempt);

            if (!(sleepCompleted)) {
                return TaskExecutionResult.cancelled(taskId, attempt, "Task retry sleep was interrupted");
            }
        }

        throw new IllegalStateException("Unreachable retry execution state");
    }

    private boolean sleepBeforeRetry(RetryPolicy retryPolicy, int attempt) {
        long delayMillis = calculateDelayMillis(retryPolicy, attempt);

        if (delayMillis == 0) {
            return true;
        }

        try {
            Thread.sleep(delayMillis);
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private long calculateDelayMillis(RetryPolicy retryPolicy, int attempt) {
        switch (retryPolicy.getStrategy()) {
            case NONE:
                return 0;
            case FIXED_DELAY:
                return retryPolicy.getInitialDelayMs();
            case EXPONENTIAL_BACKOFF:
                return (long) (retryPolicy.getInitialDelayMs() * Math.pow(2, attempt - 1));
            default:
                throw new IllegalArgumentException("Retry policy must contain a valid retry strategy");
        }
    }
}