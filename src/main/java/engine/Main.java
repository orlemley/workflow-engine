package engine;

import java.util.Map;
import engine.compilation.ExecutionPlan;
import engine.compilation.WorkflowCompiler;
import engine.execution.*;
import engine.graph.TopologicalSorter;
import engine.task.TaskRegistry;
import engine.task.tasks.FailThenSucceedTaskFactory;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.task.tasks.FailTaskFactory;
import engine.policy.RetryPolicy;
import engine.validation.WorkflowValidator;
import engine.workflow.TaskDefinition;
import engine.workflow.Workflow;

public class Main {
    public static void main(String[] args) {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print-message", new PrintMessageTaskFactory());
        registry.register("fail", new FailTaskFactory());
        registry.register("fail-then-succeed", new FailThenSucceedTaskFactory());

        Workflow workflow = new Workflow("failure-demo");

        workflow.addTask(new TaskDefinition(
                "start",
                "print-message",
                Map.of("message", "Starting workflow..."),
                RetryPolicy.exponentialBackoff(3, 1000)
        ));

        workflow.addTask(new TaskDefinition(
                "retry-test",
                "fail-then-succeed",
                Map.of("failuresBeforeSuccess", 2, "failureMessage", "Something went wrong on purpose", "successMessage", "Retry succeeded"),
                RetryPolicy.exponentialBackoff(3, 1000)
        ));

        workflow.addTask(new TaskDefinition(
                "end",
                "print-message",
                Map.of("message", "This should run if retry succeeds after failure"),
                RetryPolicy.exponentialBackoff(3, 1000)
        ));

        workflow.addDependency("start", "retry-test");
        workflow.addDependency("retry-test", "end");

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        ExecutionPlan executionPlan = compiler.createPlan(workflow);

        WorkflowExecutor executor = new WorkflowExecutor(registry, new TaskExecutor());

        WorkflowExecutionResult result = executor.execute(executionPlan);

        System.out.println("Workflow status: " + result.getStatus());

        for (TaskExecutionResult taskResult : result.getTaskResults()) {
            System.out.println(taskResult.getTaskId() + " -> " + taskResult.getStatus());
        }
    }
}