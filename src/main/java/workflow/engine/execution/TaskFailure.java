package workflow.engine.execution;

import java.util.Map;

public class TaskFailure {
    private final TaskFailureType type;
    private final TaskFailurePhase phase;
    private final Retryability retryability;
    private final String code;
    private final String message;
    private final String exceptionType;
    private final Map<String, Object> details;

    public TaskFailure(TaskFailureType type, TaskFailurePhase phase, Retryability retryability, String code, String message, String exceptionType, Map<String, Object> details) {
        if (type == null) {
            throw new IllegalArgumentException("Task failure type cannot be null");
        }

        if (phase == null) {
            throw new IllegalArgumentException("Task failure phase cannot be null");
        }

        if (retryability == null) {
            throw new IllegalArgumentException("Retryability cannot be null");
        }

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Error code cannot be null or blank");
        }

        this.type = type;
        this.phase = phase;
        this.retryability = retryability;
        this.code = code;
        this.message = message;
        this.exceptionType = exceptionType;
        this.details = details;
    }

    public TaskFailureType getType() {
        return type;
    }

    public TaskFailurePhase getPhase() {
        return phase;
    }

    public Retryability getRetryability() {
        return retryability;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public String getExceptionType() {
        return exceptionType;
    }

    public Map<String, Object> getDetails() {
        return details;
    }

    public boolean isRetryable() {
        return retryability == Retryability.RETRYABLE;
    }
}