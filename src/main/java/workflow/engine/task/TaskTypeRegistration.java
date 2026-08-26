package workflow.engine.task;

import workflow.engine.compilation.TaskInputCompiler;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.execution.TaskFailureClassifier;
import workflow.engine.execution.TaskInputMapper;
import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskOutputMapper;

public class TaskTypeRegistration<I, O> {
    private final TaskType type;
    private final ObjectSchema inputSchema;
    private final ObjectSchema outputSchema;
    private final TaskInputCompiler taskInputCompiler;
    private final TaskInputMapper<I> taskInputMapper;
    private final TaskOutputMapper<O> taskOutputMapper;
    private final TaskAttemptExecutor<I, O> taskAttemptExecutor;
    private final TaskFailureClassifier<I> taskFailureClassifier;

    public TaskTypeRegistration(TaskType type, ObjectSchema inputSchema, ObjectSchema outputSchema, TaskInputCompiler taskInputCompiler, TaskInputMapper<I> taskInputMapper, TaskOutputMapper<O> taskOutputMapper, TaskAttemptExecutor<I, O> taskAttemptExecutor, TaskFailureClassifier<I> taskFailureClassifier) {
        if (type == null) {
            throw new IllegalArgumentException("Task type cannot be null");
        }

        if (inputSchema == null) {
            throw new IllegalArgumentException("Input schema cannot be null");
        }

        if (outputSchema == null) {
            throw new IllegalArgumentException("Output schema cannot be null");
        }

        if (taskInputCompiler == null) {
            throw new IllegalArgumentException("Input compiler cannot be null");
        }

        if (taskInputMapper == null) {
            throw new IllegalArgumentException("Input mapper cannot be null");
        }

        if (taskOutputMapper == null) {
            throw new IllegalArgumentException("Output mapper cannot be null");
        }

        if (taskAttemptExecutor == null) {
            throw new IllegalArgumentException("Attempt executor cannot be null");
        }

        if (taskFailureClassifier == null) {
            throw new IllegalArgumentException("Task failure classifier cannot be null");
        }

        this.type = type;
        this.inputSchema = inputSchema;
        this.outputSchema = outputSchema;
        this.taskInputCompiler = taskInputCompiler;
        this.taskInputMapper = taskInputMapper;
        this.taskOutputMapper =  taskOutputMapper;
        this.taskAttemptExecutor = taskAttemptExecutor;
        this.taskFailureClassifier = taskFailureClassifier;
    }

    public TaskType getType() {
        return type;
    }

    public ObjectSchema getInputSchema() {
        return inputSchema;
    }

    public ObjectSchema getOutputSchema() {
        return outputSchema;
    }

    public TaskInputCompiler getInputCompiler() {
        return taskInputCompiler;
    }

    public TaskInputMapper<I> getInputMapper() {
        return taskInputMapper;
    }

    public TaskOutputMapper<O> getOutputMapper() {
        return taskOutputMapper;
    }

    public TaskAttemptExecutor<I, O> getAttemptExecutor() {
        return taskAttemptExecutor;
    }

    public TaskFailureClassifier<I> getTaskFailureClassifier() {
        return taskFailureClassifier;
    }
}