package engine.execution;

import java.util.Map;
import engine.compilation.value.ObjectSchema;
import engine.policy.RetryPolicy;
import engine.task.TaskTypeRegistration;

public class TaskExecutor {
    private final ValueValidator valueValidator;
    private static final long MAX_DELAY_MS = Long.MAX_VALUE;

    public TaskExecutor(ValueValidator valueValidator) {
        if (valueValidator == null) {
            throw new IllegalArgumentException("Output validator cannot be null");
        }

        this.valueValidator = valueValidator;
    }

    public <I, O> TaskAttemptExecutionResult execute(TaskExecutionContext context, I mappedInput, TaskTypeRegistration<I, O> taskTypeRegistration) {
        if (context == null) {
            throw new IllegalArgumentException("Task execution context cannot be null");
        }

        if (mappedInput == null) {
            throw new IllegalArgumentException("Mapped input cannot be null");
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
            throw new IllegalArgumentException("Task output mapper cannot be null");
        }

        ObjectSchema outputSchema = taskTypeRegistration.getOutputSchema();

        if (outputSchema == null) {
            throw new IllegalArgumentException("Output schema cannot be null");
        }

        String taskId = context.getTaskId();

        TaskAttemptResult<O> taskAttemptResult;

        try {
            taskAttemptResult = taskAttemptExecutor.execute(mappedInput, context);

            if (taskAttemptResult == null) {
                taskAttemptResult = TaskAttemptResult.failure(new WorkflowExecutionException("Task returned a null task attempt result"));
            }
        } catch (Exception exception) {
            taskAttemptResult = TaskAttemptResult.failure(exception);
        }

        if (taskAttemptResult.isSuccess()) {
            Map<String, Object> outputMap;

            try {
                outputMap = taskOutputMapper.map(taskAttemptResult.getOutput());
            } catch (Exception exception) {
                return new FailureTaskAttemptExecutionResult(new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.OUTPUT_MAPPING, Retryability.NON_RETRYABLE, "OUTPUT_MAPPING_FAILURE", "Task '" + taskId + "' failed output mapping", exception.getClass().getName(), null));
            }

            try {
                valueValidator.validate(taskId + ".output", outputMap, outputSchema);

                return new SuccessTaskAttemptExecutionResult(outputMap);
            } catch (Exception exception) {
                return new FailureTaskAttemptExecutionResult(new TaskFailure(TaskFailureType.ENGINE, TaskFailurePhase.OUTPUT_VALIDATION, Retryability.NON_RETRYABLE, "OUTPUT_VALIDATION_FAILURE", "Task '" + taskId + "' failed output validation", exception.getClass().getName(), outputMap));
            }
        } else {
            Throwable exception = taskAttemptResult.getError();

            TaskFailureClassifier<I> taskFailureClassifier = taskTypeRegistration.getTaskFailureClassifier();

            TaskFailure taskFailure = taskFailureClassifier.classify(mappedInput, exception, context);

            return new FailureTaskAttemptExecutionResult(taskFailure);
        }
    }
}