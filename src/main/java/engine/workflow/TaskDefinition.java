package engine.workflow;

import java.util.Map;

import engine.execution.RetryPolicy;

public class TaskDefinition {
    private final String id;
    private final String type;
    private final Map<String, Object> config;
    private final RetryPolicy retryPolicy;

    public TaskDefinition(String id, String type, Map<String, Object> config, RetryPolicy retryPolicy) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Task type cannot be null or blank");
        }

        this.id = id;
        this.type = type;
        this.config = config == null ? Map.of() : Map.copyOf(config);
        this.retryPolicy = retryPolicy == null ? RetryPolicy.none() : retryPolicy;
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }
}