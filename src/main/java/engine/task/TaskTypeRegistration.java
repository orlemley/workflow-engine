package engine.task;

import engine.compilation.TaskInputCompiler;

public class TaskTypeRegistration<I, O> {
    private final TaskType type;
    private final TaskInputCompiler taskInputCompiler;
    private final TaskInputMapper<I> taskInputMapper;
    private final TaskAttemptExecutor<I, O> taskAttemptExecutor;

    public TaskTypeRegistration(TaskType type, TaskInputCompiler taskInputCompiler, TaskInputMapper<I> taskInputMapper, TaskAttemptExecutor<I, O> taskAttemptExecutor) {
        if (type == null) {
            throw new IllegalArgumentException("Task type cannot be null");
        }

        if (taskInputCompiler == null) {
            throw new IllegalArgumentException("Input compiler cannot be null");
        }

        if (taskInputMapper == null) {
            throw new IllegalArgumentException("Input mapper cannot be null");
        }

        if (taskAttemptExecutor == null) {
            throw new IllegalArgumentException("Attempt executor cannot be null");
        }

        this.type = type;
        this.taskInputCompiler = taskInputCompiler;
        this.taskInputMapper = taskInputMapper;
        this.taskAttemptExecutor = taskAttemptExecutor;
    }

    public TaskType getType() {
        return type;
    }

    public TaskInputCompiler getInputCompiler() {
        return taskInputCompiler;
    }

    public TaskInputMapper<I> getInputMapper() {
        return taskInputMapper;
    }

    public TaskAttemptExecutor<I, O> getAttemptExecutor() {
        return taskAttemptExecutor;
    }
}