package engine.compilation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import engine.graph.TopologicalSorter;
import engine.policy.RetryPolicy;
import engine.task.TaskRegistry;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.validation.WorkflowValidator;
import engine.workflow.TaskDefinition;
import engine.workflow.Workflow;

class WorkflowCompilerTest {
    @Test
    void compileReturnsExecutionPlanForValidWorkflow() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflow.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-2");

        WorkflowCompiler compiler = new WorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        ExecutionPlan plan = compiler.createPlan(workflow);

        assertSame(workflow, plan.getWorkflow());
        assertEquals(List.of("task-1", "task-2"), plan.getExecutionOrder());
    }

    @Test
    void compileThrowsForInvalidWorkflow() {
        TaskRegistry registry = new TaskRegistry();

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "unknown",
                Map.of(),
                RetryPolicy.none()
        ));

        WorkflowCompiler compiler = new WorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        assertThrows(IllegalArgumentException.class, () -> compiler.createPlan(workflow));
    }

    @Test
    void compileThrowsForCyclicWorkflow() {
        TaskRegistry registry = new TaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        Workflow workflow = new Workflow("workflow-1");

        workflow.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflow.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflow.addDependency("task-1", "task-2");
        workflow.addDependency("task-2", "task-1");

        WorkflowCompiler compiler = new WorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        assertThrows(IllegalArgumentException.class, () -> compiler.createPlan(workflow));
    }
}