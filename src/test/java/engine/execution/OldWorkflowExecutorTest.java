package engine.execution;

import java.util.Map;

import engine.compilation.OldCompiledWorkflow;
import engine.compilation.OldWorkflowCompiler;
import engine.resolution.TaskOutputConverter;
import engine.task.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import engine.graph.TopologicalSorter;
import engine.validation.WorkflowValidator;
import engine.policy.RetryPolicy;
import engine.workflow.WorkflowDefinition;
import engine.workflow.TaskDefinition;

public class OldWorkflowExecutorTest {
    @Test
    void successfulWorkflowReturnsSuccessResult() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(validator, sorter);

        OldWorkflowExecutor oldWorkflowExecutor = new OldWorkflowExecutor(registry, new OldTaskExecutor(), new TaskOutputConverter());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", "success", Map.of("output", "success output"), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");

        OldCompiledWorkflow compiledWorkflow = compiler.createPlan(workflowDefinition);

        WorkflowExecutionResult workflowExecutionResult = oldWorkflowExecutor.execute(compiledWorkflow);

        TaskExecutionResult taskExecutionResult = workflowExecutionResult.getTaskResults().get(1);

        assertEquals(WorkflowStatus.SUCCESS, workflowExecutionResult.getStatus());
        assertEquals(2, workflowExecutionResult.getTaskResults().size());
        assertEquals("task-2", taskExecutionResult.getTaskId());
        assertEquals(TaskStatus.SUCCESS, taskExecutionResult.getStatus());
        assertEquals("success output", taskExecutionResult.getOutput());
    }

    @Test
    void failedTaskMakesWorkflowFailedAndSkipsRemainingTasks() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());
        registry.register("failure", new FailureTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(validator, sorter);

        OldWorkflowExecutor oldWorkflowExecutor = new OldWorkflowExecutor(registry, new OldTaskExecutor(), new TaskOutputConverter());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", "failure", Map.of("message", "failure message"), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-3", "success", Map.of("output", "success output"), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        OldCompiledWorkflow compiledWorkflow = compiler.createPlan(workflowDefinition);

        WorkflowExecutionResult workflowExecutionResult = oldWorkflowExecutor.execute(compiledWorkflow);

        assertEquals(WorkflowStatus.FAILED, workflowExecutionResult.getStatus());
        assertEquals(3, workflowExecutionResult.getTaskResults().size());
        assertEquals(TaskStatus.SUCCESS, workflowExecutionResult.getTaskResults().get(0).getStatus());
        assertEquals("task-1", workflowExecutionResult.getTaskResults().get(0).getTaskId());
        assertEquals(TaskStatus.FAILED, workflowExecutionResult.getTaskResults().get(1).getStatus());
        assertEquals("task-2", workflowExecutionResult.getTaskResults().get(1).getTaskId());
        assertEquals(TaskStatus.SKIPPED, workflowExecutionResult.getTaskResults().get(2).getStatus());
        assertEquals("task-3", workflowExecutionResult.getTaskResults().get(2).getTaskId());
    }

    @Test
    void taskCanReadPreviousTaskOutputFromContext() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());
        registry.register("read-output", new ReadOutputTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(validator, sorter);

        OldWorkflowExecutor oldWorkflowExecutor = new OldWorkflowExecutor(registry, new OldTaskExecutor(), new TaskOutputConverter());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", "read-output", Map.of("sourceTaskId", "task-1"), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");

        OldCompiledWorkflow compiledWorkflow = compiler.createPlan(workflowDefinition);

        WorkflowExecutionResult workflowExecutionResult = oldWorkflowExecutor.execute(compiledWorkflow);

        TaskExecutionResult readOutputTaskResult = workflowExecutionResult.getTaskResults().get(1);

        assertEquals(WorkflowStatus.SUCCESS, workflowExecutionResult.getStatus());
        assertEquals(2, workflowExecutionResult.getTaskResults().size());
        assertEquals("task-2", readOutputTaskResult.getTaskId());
        assertEquals(TaskStatus.SUCCESS, readOutputTaskResult.getStatus());
        assertEquals("success output", readOutputTaskResult.getOutput());
    }

    private static class SuccessTaskFactoryTest implements TaskFactory {
        @Override
        public WorkflowTask create(TaskDefinition definition) {
            Map<String, Object> config = definition.getConfig();

            String output = (String) config.get("output");

            return new SuccessTaskTest(output);
        }
    }

    private static class SuccessTaskTest implements WorkflowTask {
        private final String output;

        private SuccessTaskTest(String output) {
            this.output = output;
        }

        @Override
        public TaskResult execute(TaskContext context) {
            return TaskResult.success(output, "success message");
        }
    }

    private static class FailureTaskFactoryTest implements TaskFactory {
        @Override
        public WorkflowTask create(TaskDefinition definition) {
            Map<String, Object> config = definition.getConfig();

            String message = (String) config.get("message");

            return new FailureTaskTest(message);
        }
    }

    private static class FailureTaskTest implements WorkflowTask {
        private final String message;

        private FailureTaskTest(String message) {
            this.message = message;
        }

        @Override
        public TaskResult execute(TaskContext context) {
            return TaskResult.failure(message);
        }
    }

    private static class ReadOutputTaskFactoryTest implements TaskFactory {
        @Override
        public WorkflowTask create(TaskDefinition definition) {
            Map<String, Object> config = definition.getConfig();

            String sourceTaskId = (String) config.get("sourceTaskId");

            return new ReadOutputTaskTest(sourceTaskId);
        }
    }

    private static class ReadOutputTaskTest implements WorkflowTask {
        private final String sourceTaskId;

        private ReadOutputTaskTest(String sourceTaskId) {
            this.sourceTaskId = sourceTaskId;
        }

        @Override
        public TaskResult execute(TaskContext context) {
            return TaskResult.success(context.getOutput(sourceTaskId), "success message");
        }
    }
}