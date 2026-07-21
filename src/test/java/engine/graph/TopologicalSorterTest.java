package engine.graph;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.TaskType;
import engine.workflow.TaskDefinition;
import engine.workflow.WorkflowDefinition;

class TopologicalSorterTest {

    private final TopologicalSorter sorter = new TopologicalSorter();

    @Test
    void sortsLinearDependencyChain() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("test", 1), Map.of(), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        List<String> order = sorter.sort(workflowDefinition);

        assertEquals(List.of("task-1", "task-2", "task-3"), order);
    }

    @Test
    void putsPrerequisitesBeforeDependents() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-4", new TaskType("test", 1), Map.of(), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-1", "task-3");
        workflowDefinition.addDependency("task-2", "task-4");
        workflowDefinition.addDependency("task-3", "task-4");

        List<String> order = sorter.sort(workflowDefinition);

        assertEquals(4, order.size());
        assertTrue(order.containsAll(List.of("task-1", "task-2", "task-3", "task-4")));
        assertTrue(order.indexOf("task-1") < order.indexOf("task-2"));
        assertTrue(order.indexOf("task-1") < order.indexOf("task-3"));
        assertTrue(order.indexOf("task-2") < order.indexOf("task-4"));
        assertTrue(order.indexOf("task-3") < order.indexOf("task-4"));
    }

    @Test
    void throwsIfCycle() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow-1");

        workflowDefinition.addTask(new TaskDefinition("task-1", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-2", new TaskType("test", 1), Map.of(), RetryPolicy.none()));
        workflowDefinition.addTask(new TaskDefinition("task-3", new TaskType("test", 1), Map.of(), RetryPolicy.none()));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");
        workflowDefinition.addDependency("task-3", "task-1");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> sorter.sort(workflowDefinition));

        assertEquals("Workflow contains a cycle", exception.getMessage());
    }
}