package workflow.engine.execution;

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