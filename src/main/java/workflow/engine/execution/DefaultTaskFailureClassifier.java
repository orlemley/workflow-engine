package workflow.engine.execution;

import workflow.engine.task.tasks.NonRetryableTaskException;

import java.util.Map;

public class DefaultTaskFailureClassifier<I> implements TaskFailureClassifier<I> {
    @Override
    public TaskFailure classify(I input, Throwable error, TaskExecutionContext context) {
        if (error == null) {
            throw new IllegalArgumentException("Error cannot be null");
        }

        String rawErrorMessage = error.getMessage();

        String errorMessage;

        if (rawErrorMessage == null || rawErrorMessage.isBlank()) {
            errorMessage = error.getClass().getSimpleName();
        } else {
            errorMessage = rawErrorMessage;
        }

        // This does NOT cover all non retryable task exceptions
        // It only covers ones specifically thrown as NonRetryableTaskException
        // Mostly meant for non idempotent tasks
        if (error instanceof NonRetryableTaskException) {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.NON_RETRYABLE,
                    "NON_RETRYABLE_TASK_EXCEPTION",
                    errorMessage,
                    error.getClass().getName(),
                    Map.of()
            );
        } else {
            return new TaskFailure(
                    TaskFailureType.TASK,
                    TaskFailurePhase.TASK_EXECUTION,
                    Retryability.UNKNOWN,
                    "UNCLASSIFIED_TASK_ERROR",
                    errorMessage,
                    error.getClass().getName(),
                    Map.of()
            );
        }
    }
}