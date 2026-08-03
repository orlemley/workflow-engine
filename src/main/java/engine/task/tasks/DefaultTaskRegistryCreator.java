package engine.task.tasks;

import engine.compilation.ValueCompiler;
import engine.execution.DefaultTaskFailureClassifier;
import engine.task.TaskRegistry;
import engine.task.TaskRegistryBuilder;
import engine.task.TaskType;
import engine.task.TaskTypeRegistration;
import engine.task.tasks.printmessage.*;
import engine.task.tasks.readfile.*;
import engine.task.tasks.writefile.*;

public class DefaultTaskRegistryCreator {
    public TaskRegistry createRegistry() {
        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();

        taskRegistryBuilder = registerInto(taskRegistryBuilder);

        return taskRegistryBuilder.buildTaskRegistry();
    }

    public TaskRegistryBuilder registerInto(TaskRegistryBuilder taskRegistryBuilder) {
        taskRegistryBuilder.register(
                new TaskTypeRegistration<PrintMessageTaskInput, PrintMessageTaskOutput>(
                        new TaskType("print.message", 1),
                        PrintMessageTaskSchema.getInputSchema(),
                        PrintMessageTaskSchema.getOutputSchema(),
                        new PrintMessageTaskInputCompiler(PrintMessageTaskSchema.getInputSchema(), new ValueCompiler()),
                        new PrintMessageTaskInputMapper(),
                        new PrintMessageTaskOutputMapper(),
                        new PrintMessageTaskAttemptExecutor(),
                        new DefaultTaskFailureClassifier<>()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<ReadFileTaskInput, ReadFileTaskOutput>(
                        new TaskType("file.read", 1),
                        ReadFileTaskSchema.getInputSchema(),
                        ReadFileTaskSchema.getOutputSchema(),
                        new ReadFileTaskInputCompiler(ReadFileTaskSchema.getInputSchema(), new ValueCompiler()),
                        new ReadFileTaskInputMapper(),
                        new ReadFileTaskOutputMapper(),
                        new ReadFileTaskAttemptExecutor(),
                        new ReadFileTaskFailureClassifier()
                )
        );

        taskRegistryBuilder.register(
                new TaskTypeRegistration<WriteFileTaskInput, WriteFileTaskOutput>(
                        new TaskType("file.write", 1),
                        WriteFileTaskSchema.getInputSchema(),
                        WriteFileTaskSchema.getOutputSchema(),
                        new WriteFileTaskInputCompiler(WriteFileTaskSchema.getInputSchema(), new ValueCompiler()),
                        new WriteFileTaskInputMapper(),
                        new WriteFileTaskOutputMapper(),
                        new WriteFileTaskAttemptExecutor(),
                        new WriteFileTaskFailureClassifier()
                )
        );

        return taskRegistryBuilder;
    }
}