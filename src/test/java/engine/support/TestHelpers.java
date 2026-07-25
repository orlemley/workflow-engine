package engine.support;

import engine.compilation.*;
import engine.compilation.value.*;
import engine.policy.RetryPolicy;
import engine.state.WorkflowState;
import engine.support.implementations.basic.*;
import engine.support.implementations.failthensucceed.*;
import engine.task.TaskRegistry;
import engine.task.TaskRegistryBuilder;
import engine.task.TaskType;
import engine.task.TaskTypeRegistration;
import engine.workflow.TaskDefinition;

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
                new ExampleTaskAttemptExecutor()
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
                new ExampleFailThenSucceedTaskAttemptExecutor()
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
                new ExampleTaskAttemptExecutor()
        );
    }

    public static CompiledWorkflow createTestWorkflow() {
        CompiledTask task1 = new CompiledTask("task-1", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none());
        CompiledTask task2 = new CompiledTask("task-2", new TaskType("test", 1), new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none());

        return new CompiledWorkflow(
                "workflow",
                Map.of("task-1", task1, "task-2", task2),
                Map.of(
                        "task-1", Set.of(),
                        "task-2", Set.of("task-1")
                ),
                Map.of(
                        "task-1", Set.of("task-2"),
                        "task-2", Set.of()
                ),
                List.of("task-1", "task-2")
        );
    }

    public static TaskDefinition createBasicTaskWithInputField(String id, String input) {
        return new TaskDefinition(
                id,
                new TaskType("basic", 1),
                Map.of("exampleInput", input),
                RetryPolicy.none()
        );
    }

    public static TaskDefinition createBasicTaskWithEmptyInput(String id) {
        return new TaskDefinition(
                id,
                new TaskType("basic", 1),
                Map.of(),
                RetryPolicy.none()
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
                RetryPolicy.none()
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
                RetryPolicy.none()
        );
    }

    public static WorkflowState createTestWorkflowState() {
        TaskType type = new TaskType("test", 1);
        CompiledTask task1 = new CompiledTask("task-1", type, new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none());
        CompiledTask task2 = new CompiledTask("task-2", type, new CompiledTaskInput(new ObjectValue(Map.of())), RetryPolicy.none());
        CompiledWorkflow workflow = new CompiledWorkflow("workflow-1", Map.of("task-1", task1, "task-2", task2),
                Map.of("task-1", Set.of(), "task-2", Set.of()),
                Map.of("task-1", Set.of(), "task-2", Set.of()), List.of("task-1", "task-2"));
        return new WorkflowState(workflow);
    }

    public static TaskCompilationContext createTestTaskCompilationContext(String currentTaskId, List<String> otherTaskIds) {
        TaskType type = new TaskType("test", 1);

        TaskTypeRegistration registration = TestHelpers.createBasicTestRegistration(type);

        TaskRegistryBuilder builder = new TaskRegistryBuilder();
        builder.register(registration);

        TaskRegistry registry = builder.buildTaskRegistry();

        Map<String, TaskDefinition> definitions = new java.util.LinkedHashMap<>();

        definitions.put(currentTaskId, new TaskDefinition(currentTaskId, type, Map.of(), RetryPolicy.none()));

        for (String taskId : otherTaskIds) {
            definitions.put(taskId, new TaskDefinition(taskId, type, Map.of(), RetryPolicy.none()));
        }

        return new TaskCompilationContext(currentTaskId, definitions, registry);
    }
}