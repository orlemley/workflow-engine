package workflow.engine.compilation;

import workflow.engine.task.TaskType;
import workflow.engine.policy.RetryPolicy;

public class CompiledTask {
    private final String taskId;
    private final TaskType type;
    private final CompiledTaskInput compiledTaskInput;
    private final RetryPolicy retryPolicy;
    private final CompiledTaskCondition compiledTaskCondition;
    private final boolean allowSkippedPredecessors;

    public CompiledTask(String taskId, TaskType type, CompiledTaskInput compiledTaskInput, RetryPolicy retryPolicy, CompiledTaskCondition compiledTaskCondition, boolean allowSkippedPredecessors) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (type == null) {
            throw new IllegalArgumentException("Type cannot be null");
        }

        if (compiledTaskInput == null) {
            throw new IllegalArgumentException("Compiled task input cannot be null");
        }

        if (retryPolicy == null) {
            throw new IllegalArgumentException("Retry policy cannot be null");
        }

        this.taskId = taskId;
        this.type = type;
        this.compiledTaskInput = compiledTaskInput;
        this.retryPolicy = retryPolicy;
        this.compiledTaskCondition = compiledTaskCondition;
        this.allowSkippedPredecessors = allowSkippedPredecessors;
    }

    public String getTaskId() {
        return taskId;
    }

    public TaskType getType() {
        return type;
    }

    public CompiledTaskInput getCompiledTaskInput() {
        return compiledTaskInput;
    }

    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }

    public CompiledTaskCondition getCompiledTaskCondition() {
        return compiledTaskCondition;
    }

    public boolean allowsSkippedPredecessors() {
        return allowSkippedPredecessors;
    }
}