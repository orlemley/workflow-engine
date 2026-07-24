package engine.execution;

import java.util.List;
import java.util.Map;
import java.util.Set;
import engine.compilation.OutputReference;
import engine.compilation.value.OutputReferenceValue;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.CompiledTask;
import engine.compilation.CompiledTaskInput;
import engine.compilation.CompiledWorkflow;
import engine.compilation.value.ObjectValue;
import engine.policy.RetryPolicy;
import engine.resolution.TaskInputResolver;
import engine.support.TestHelpers;
import engine.task.TaskRegistry;
import engine.task.TaskRegistryBuilder;
import engine.task.TaskType;

class WorkflowExecutorTest {

    @Test
    void executesIndependentTasksSuccessfully() {
        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder().register(TestHelpers.createBasicTestRegistration(new TaskType("basic", 1)));
        TaskRegistry registry = taskRegistryBuilder.buildTaskRegistry();

        CompiledTask task1 = TestHelpers.createBasicCompiledTaskWithInputField("task-1", "input 1");
        CompiledTask task2 = TestHelpers.createBasicCompiledTaskWithInputField("task-2", "input 2");

        CompiledWorkflow workflow = new CompiledWorkflow(
                "workflow-1",
                Map.of("task-1", task1, "task-2", task2),
                Map.of("task-1", Set.of(), "task-2", Set.of()),
                Map.of("task-1", Set.of(), "task-2", Set.of()),
                List.of("task-1", "task-2")
        );

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskInputResolver(), new TaskExecutor(new ValueValidator()));

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(workflow);

        Map<String, TaskExecutionResult> taskExecutionResults = workflowExecutionResult.getTaskExecutionResults();

        TaskExecutionResult taskExecutionResult1 = taskExecutionResults.get("task-1");
        TaskExecutionResult taskExecutionResult2 = taskExecutionResults.get("task-2");

        assertEquals(WorkflowStatus.SUCCEEDED, workflowExecutionResult.getWorkflowStatus());

        assertEquals(TaskStatus.SUCCEEDED, taskExecutionResult1.getStatus());
        assertEquals(TaskStatus.SUCCEEDED, taskExecutionResult2.getStatus());

        assertEquals(Map.of("exampleOutput", "input 1 executed"), taskExecutionResult1.getOutput());
        assertEquals(Map.of("exampleOutput", "input 2 executed"), taskExecutionResult2.getOutput());
    }

    @Test
    void skipsDependentTaskWhenPredecessorFails() {
        TaskType failThenSucceedType = new TaskType("fail.then.succeed", 1);
        TaskType basicType = new TaskType("basic", 1);

        TaskRegistryBuilder taskRegistryBuilder= new TaskRegistryBuilder()
                .register(TestHelpers.createFailThenSucceedTestRegistration(failThenSucceedType))
                .register(TestHelpers.createBasicTestRegistration(basicType));

        TaskRegistry registry = taskRegistryBuilder.buildTaskRegistry();

        CompiledTask task1 = TestHelpers.createFailThenSucceedCompiledTaskWithInputFields("task-1", "input 1", 1);
        CompiledTask task2 = TestHelpers.createBasicCompiledTaskWithInputField("task-1", "input 2");

        CompiledWorkflow workflow = new CompiledWorkflow(
                "workflow-1",
                Map.of(
                        "task-1", task1,
                        "task-2", task2
                ),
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

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskInputResolver(), new TaskExecutor(new ValueValidator()));

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(workflow);

        Map<String, TaskExecutionResult> taskExecutionResults = workflowExecutionResult.getTaskExecutionResults();

        TaskExecutionResult taskExecutionResult1 = taskExecutionResults.get("task-1");

        TaskExecutionResult taskExecutionResult2 = taskExecutionResults.get("task-2");

        assertEquals(WorkflowStatus.FAILED, workflowExecutionResult.getWorkflowStatus());

        assertEquals(TaskStatus.FAILED, taskExecutionResult1.getStatus());
        assertEquals(1, taskExecutionResult1.getAttemptCount());

        assertEquals(TaskStatus.SKIPPED, taskExecutionResult2.getStatus());
        assertEquals(0, taskExecutionResult2.getAttemptCount());
        assertNull(taskExecutionResult2.getOutput());
        assertNull(taskExecutionResult2.getError());
        assertTrue(taskExecutionResult2.getMessage().contains("task-1"));
    }

    @Test
    void convertsInputResolutionFailureIntoFailedResult() {
        TaskType type = new TaskType("basic", 1);

        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder().register(TestHelpers.createBasicTestRegistration(type));
        TaskRegistry registry = taskRegistryBuilder.buildTaskRegistry();

        CompiledTask task2 = new CompiledTask(
                "task-2",
                type,
                new CompiledTaskInput(
                        new ObjectValue(
                                Map.of(
                                        "exampleInput", new OutputReferenceValue(new OutputReference("task-1", "exampleOutput"))
                                )
                        )
                ),
                RetryPolicy.none()
        );

        CompiledWorkflow workflow = new CompiledWorkflow(
                "workflow-1",
                Map.of("task-2", task2),
                Map.of("task-2", Set.of()),
                Map.of("task-2", Set.of()),
                List.of("task-2")
        );

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskInputResolver(), new TaskExecutor(new ValueValidator()));

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(workflow);

        TaskExecutionResult taskExecutionResult = workflowExecutionResult.getTaskExecutionResults().get("task-2");

        assertEquals(WorkflowStatus.FAILED, workflowExecutionResult.getWorkflowStatus());
        assertEquals(TaskStatus.FAILED, taskExecutionResult.getStatus());
        assertEquals(0, taskExecutionResult.getAttemptCount());
        assertNotNull(taskExecutionResult.getError());
    }
}