package engine.compilation;

import engine.task.OldTaskRegistry;
import engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import engine.graph.TopologicalSorter;
import engine.policy.RetryPolicy;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.validation.WorkflowValidator;
import engine.workflow.TaskDefinition;

class WorkflowCompilerTest {
    @Test
    void compileReturnsExecutionPlanForValidWorkflow() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflowDefinition.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-2");

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        OldCompiledWorkflow plan = compiler.createPlan(workflowDefinition);

        assertSame(workflowDefinition, plan.getWorkflow());
        assertEquals(List.of("task-1", "task-2"), plan.getExecutionOrder());
    }

    @Test
    void compileThrowsForInvalidWorkflow() {
        OldTaskRegistry registry = new OldTaskRegistry();

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "unknown",
                Map.of(),
                RetryPolicy.none()
        ));

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        assertThrows(IllegalArgumentException.class, () -> compiler.createPlan(workflowDefinition));
    }

    @Test
    void compileThrowsForCyclicWorkflow() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "start"),
                RetryPolicy.none()
        ));

        workflowDefinition.addTask(new TaskDefinition(
                "task-2",
                "print.message",
                Map.of("message", "end"),
                RetryPolicy.none()
        ));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-1");

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());

        assertThrows(IllegalArgumentException.class, () -> compiler.createPlan(workflowDefinition));
    }
}