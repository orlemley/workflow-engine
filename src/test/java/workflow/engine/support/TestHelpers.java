package workflow.engine.support;

import workflow.engine.compilation.*;
import workflow.engine.compilation.value.*;
import workflow.engine.execution.DefaultTaskFailureClassifier;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.support.implementations.basic.*;
import workflow.engine.support.implementations.failthensucceed.*;
import workflow.engine.support.implementations.basic.*;
import workflow.engine.support.implementations.failthensucceed.*;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.engine.workflow.Dependency;
import workflow.engine.workflow.TaskDefinition;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TestHelpers {
    public static TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> createBasicTestRegistration(TaskType type) {
        return new TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput>(
                type,
                ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true)), true),
                ObjectSchema.restricted(Map.of("exampleOutput", StringSchema.open(true)), true),
                new ExampleTaskInputCompiler(ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true)), true), new ValueCompiler()),
                new ExampleTaskInputMapper(),
                new ExampleTaskOutputMapper(),
                new ExampleTaskAttemptExecutor(),
                new DefaultTaskFailureClassifier<>()
        );
    }

    public static TaskTypeRegistration<ExampleFailThenSucceedTaskInput, ExampleFailThenSucceedTaskOutput> createFailThenSucceedTestRegistration(TaskType type) {
        return new TaskTypeRegistration<ExampleFailThenSucceedTaskInput, ExampleFailThenSucceedTaskOutput>(
                type,
                ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true), "failuresBeforeSuccess", IntegerSchema.open(true)), true),
                ObjectSchema.restricted(Map.of("exampleOutput", StringSchema.open(true), "failuresBeforeSuccess", IntegerSchema.open(true)), true),
                new ExampleFailThenSucceedTaskInputCompiler(ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true), "failuresBeforeSuccess", IntegerSchema.open(true)), true), new ValueCompiler()),
                new ExampleFailThenSucceedTaskInputMapper(),
                new ExampleFailThenSucceedTaskOutputMapper(),
                new ExampleFailThenSucceedTaskAttemptExecutor(),
                new DefaultTaskFailureClassifier<>()
        );
    }

    public static TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> createSchemaMismatchTestRegistration(TaskType type) {
        return new TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput>(
                type,
                ObjectSchema.restricted(Map.of("exampleInput", IntegerSchema.open(true)), true),
                ObjectSchema.restricted(Map.of("exampleOutput", IntegerSchema.open(true)), true),
                new ExampleTaskInputCompiler(ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true)), true), new ValueCompiler()),
                new ExampleTaskInputMapper(),
                new ExampleTaskOutputMapper(),
                new ExampleTaskAttemptExecutor(),
                new DefaultTaskFailureClassifier<>()
        );
    }

    public static CompiledWorkflow createTestWorkflow() {
        CompiledTask task1 = new CompiledTask("task-1", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false);
        CompiledTask task2 = new CompiledTask("task-2", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none(), null, false);

        return new CompiledWorkflow(
                "workflow",
                Map.of("task-1", task1, "task-2", task2),
                Set.of(new Dependency("task-1", "task-2")),
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of("task-1")
                ),
                Map.of(
                        "task-1", Set.of("task-2"),
                        "task-2", Set.of()
                ),
                Set.of("task-1"),
                List.of("task-1", "task-2")
        );
    }

    public static TaskDefinition createBasicTaskWithInputField(String id, String input) {
        return new TaskDefinition(
                id,
                new TaskType("basic", 1),
                Map.of("exampleInput", input),
                RetryPolicy.none(),
                null,
                false
        );
    }

    public static TaskDefinition createBasicTaskWithEmptyInput(String id) {
        return new TaskDefinition(
                id,
                new TaskType("basic", 1),
                Map.of(),
                RetryPolicy.none(),
                null,
                false
        );
    }

    public static CompiledTask createBasicCompiledTaskWithInputField(String taskId, String input) {
        return new CompiledTask(
                taskId,
                new TaskType("basic", 1),
                new CompiledTaskInput(
                        new ObjectValue(
                                Map.of(
                                        "exampleInput", new LiteralValue(input)
                                )
                        )
                ),
                RetryPolicy.none(),
                null,
                false
        );
    }

    public static CompiledTask createFailThenSucceedCompiledTaskWithInputFields(String taskId, String exampleInput, int failuresBeforeSuccess) {
        return new CompiledTask(
                taskId,
                new TaskType("fail.then.succeed", 1),
                new CompiledTaskInput(
                        new ObjectValue(
                                Map.of(
                                        "exampleInput", new LiteralValue(exampleInput),
                                        "failuresBeforeSuccess", new LiteralValue(failuresBeforeSuccess)
                                )
                        )
                ),
                RetryPolicy.none(),
                null,
                false
        );
    }

    public static TaskCompilationContext createTestTaskCompilationContext(String currentTaskId, List<String> otherTaskIds) {
        TaskType type = new TaskType("test", 1);

        TaskTypeRegistration registration = TestHelpers.createBasicTestRegistration(type);

        TaskRegistryBuilder builder = new TaskRegistryBuilder();
        builder.register(registration);

        TaskRegistry registry = builder.buildTaskRegistry();

        Map<String, TaskDefinition> definitions = new java.util.LinkedHashMap<>();

        definitions.put(currentTaskId, new TaskDefinition(currentTaskId, type, Map.of(), RetryPolicy.none(), null, false));

        for (String taskId : otherTaskIds) {
            definitions.put(taskId, new TaskDefinition(taskId, type, Map.of(), RetryPolicy.none(), null, false));
        }

        return new TaskCompilationContext(currentTaskId, definitions, registry);
    }

    public TaskTypeRegistration<ExampleTaskInput, ExampleTaskOutput> createRecordingTaskRegistration(List<String> executionOrder) {
        return new TaskTypeRegistration<>(
                new TaskType("recording-task", 1),
                ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true)), true),
                ObjectSchema.restricted(Map.of("exampleOutput", StringSchema.open(true)), true),
                new ExampleTaskInputCompiler(ObjectSchema.restricted(Map.of("exampleInput", StringSchema.open(true)), true), new ValueCompiler()),
                new ExampleTaskInputMapper(),
                new ExampleTaskOutputMapper(),
                (input, context) -> {
                    executionOrder.add(context.getTaskId());

                    return TaskAttemptResult.success(new ExampleTaskOutput(input.getExampleInput() + " executed"));
                },
                new DefaultTaskFailureClassifier<>()
        );
    }
}