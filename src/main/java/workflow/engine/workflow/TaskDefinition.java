package workflow.engine.workflow;

import java.util.Map;

import workflow.engine.policy.RetryPolicy;
import workflow.engine.task.TaskCondition;
import workflow.engine.task.TaskType;

public class TaskDefinition {
    private final String id;
    private final TaskType type;
    private final Map<String, Object> config;
    private final RetryPolicy retryPolicy;
    private final TaskCondition taskCondition;
    private final boolean allowSkippedPredecessors;

    public TaskDefinition(String id, TaskType type, Map<String, Object> config, RetryPolicy retryPolicy, TaskCondition taskCondition, boolean allowSkippedPredecessors) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (type == null) {
            throw new IllegalArgumentException("Task type cannot be null");
        }

        String typeName = type.getName();

        if (typeName == null || typeName.isBlank()) {
            throw new IllegalArgumentException("Task type name cannot be null or blank");
        }

        Integer typeVersion = type.getVersion();

        if (typeVersion == null || typeVersion < 1) {
            throw new IllegalArgumentException("Task type version cannot be null or less than 1");
        }

        this.id = id;
        this.type = type;
        this.config = config == null ? Map.of() : Map.copyOf(config);
        this.retryPolicy = retryPolicy == null ? RetryPolicy.none() : retryPolicy;
        this.taskCondition = taskCondition;
        this.allowSkippedPredecessors = allowSkippedPredecessors;
    }

    public String getId() {
        return id;
    }

    public TaskType getType() {
        return type;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }

    public TaskCondition getTaskCondition() {
        return taskCondition;
    }

    public boolean allowsSkippedPredecessors() {
        return allowSkippedPredecessors;
    }
}