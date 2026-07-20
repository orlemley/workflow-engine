package engine.execution;

import java.util.Map;
import engine.compilation.value.ObjectSchema;
import engine.policy.RetryPolicy;
import engine.task.TaskTypeRegistration;

public class TaskExecutor {
    private final OutputValidator outputValidator;

    public TaskExecutor(OutputValidator outputValidator) {
        if (outputValidator == null) {
            throw new IllegalArgumentException("Output validator cannot be null");
        }

        this.outputValidator = outputValidator;
    }

    public <I, O> TaskExecutionResult execute(String taskId, I mappedInput, RetryPolicy retryPolicy, TaskTypeRegistration<I, O> taskTypeRegistration) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (mappedInput == null) {
            throw new IllegalArgumentException("Mapped input cannot be null");
        }

        if (retryPolicy == null) {
            throw new IllegalArgumentException("Retry policy cannot be null");
        }

        if (taskTypeRegistration == null) {
            throw new IllegalArgumentException("Task type registration cannot be null");
        }

        TaskAttemptExecutor<I, O> taskAttemptExecutor = taskTypeRegistration.getAttemptExecutor();

        if (taskAttemptExecutor == null) {
            throw new IllegalArgumentException("Task attempt executor cannot be null");
        }

        TaskOutputMapper<O> taskOutputMapper = taskTypeRegistration.getOutputMapper();

        if (taskOutputMapper == null) {
            throw new IllegalArgumentException("Task input mapper cannot be null");
        }

        ObjectSchema outputSchema = taskTypeRegistration.getOutputSchema();

        if (outputSchema == null) {
            throw new IllegalArgumentException("Output schema cannot be null");
        }

        int maxAttempts = retryPolicy.getMaxAttempts();;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            TaskExecutionContext taskExecutionContext = new TaskExecutionContext(taskId, attempt);

            TaskAttemptResult<O> taskAttemptResult;

            try {
                taskAttemptResult = taskAttemptExecutor.execute(mappedInput, taskExecutionContext);
            } catch (Exception exception) {
                taskAttemptResult = TaskAttemptResult.failure(exception);
            }

            if (taskAttemptResult.isSuccess()) {
                try {
                    outputValidator.validate(taskId + ".output", taskAttemptResult.getOutput(), outputSchema);

                    Map<String, Object> outputMap = taskOutputMapper.map(taskAttemptResult.getOutput());

                    return TaskExecutionResult.success(taskId, outputMap, attempt);
                } catch (WorkflowExecutionException exception) {
                    taskAttemptResult = TaskAttemptResult.failure(exception);
                }
            }

            if (attempt == maxAttempts) {
                return TaskExecutionResult.failure(taskId, attempt, taskAttemptResult.getError());
            }

            boolean sleepCompleted = sleepBeforeRetry(retryPolicy, attempt);

            if(!(sleepCompleted)) {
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