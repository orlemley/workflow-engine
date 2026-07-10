package engine.execution;

import java.util.Map;

import engine.interpolation.TaskOutputConverter;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.ExecutionPlan;
import engine.compilation.WorkflowCompiler;
import engine.graph.TopologicalSorter;
import engine.validation.WorkflowValidator;
import engine.task.TaskRegistry;
import engine.task.WorkflowTask;
import engine.task.TaskResult;
import engine.task.TaskContext;
import engine.task.TaskFactory;
import engine.policy.RetryPolicy;
import engine.workflow.Workflow;
import engine.workflow.TaskDefinition;

public class WorkflowExecutorTest {
    @Test
    void successfulWorkflowReturnsSuccessResult() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskExecutor(), new TaskOutputConverter());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflow.addTask(new TaskDefinition("task-2", "success", Map.of("output", "success output"), RetryPolicy.none()));

        workflow.addDependency("task-1", "task-2");

        ExecutionPlan executionPlan = compiler.createPlan(workflow);

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(executionPlan);

        TaskExecutionResult taskExecutionResult = workflowExecutionResult.getTaskResults().get(1);

        assertEquals(WorkflowStatus.SUCCESS, workflowExecutionResult.getStatus());
        assertEquals(2, workflowExecutionResult.getTaskResults().size());
        assertEquals("task-2", taskExecutionResult.getTaskId());
        assertEquals(TaskStatus.SUCCESS, taskExecutionResult.getStatus());
        assertEquals("success output", taskExecutionResult.getOutput());
    }

    @Test
    void failedTaskMakesWorkflowFailedAndSkipsRemainingTasks() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());
        registry.register("failure", new FailureTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskExecutor(), new TaskOutputConverter());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflow.addTask(new TaskDefinition("task-2", "failure", Map.of("message", "failure message"), RetryPolicy.none()));
        workflow.addTask(new TaskDefinition("task-3", "success", Map.of("output", "success output"), RetryPolicy.none()));

        workflow.addDependency("task-1", "task-2");
        workflow.addDependency("task-2", "task-3");

        ExecutionPlan executionPlan = compiler.createPlan(workflow);

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(executionPlan);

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
        TaskRegistry registry = new TaskRegistry();

        registry.register("success", new SuccessTaskFactoryTest());
        registry.register("read-output", new ReadOutputTaskFactoryTest());

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, new TaskExecutor(), new TaskOutputConverter());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition("task-1", "success", Map.of("output", "success output"), RetryPolicy.none()));
        workflow.addTask(new TaskDefinition("task-2", "read-output", Map.of("sourceTaskId", "task-1"), RetryPolicy.none()));

        workflow.addDependency("task-1", "task-2");

        ExecutionPlan executionPlan = compiler.createPlan(workflow);

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(executionPlan);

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