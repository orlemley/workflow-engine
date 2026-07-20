package engine.graph;

import engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import engine.policy.RetryPolicy;
import engine.workflow.TaskDefinition;

class TopologicalSorterTest {

    @Test
    void sortsSingleDependencyInCorrectOrder() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow");

        workflowDefinition.addTask(task("task-1"));
        workflowDefinition.addTask(task("task-2"));

        workflowDefinition.addDependency("task-1", "task-2");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflowDefinition);

        assertEquals(List.of("task-1", "task-2"), order);
    }

    @Test
    void sortsChainInCorrectOrder() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow");

        workflowDefinition.addTask(task("task-1"));
        workflowDefinition.addTask(task("task-2"));
        workflowDefinition.addTask(task("task-3"));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-3");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflowDefinition);

        assertEquals(List.of("task-1", "task-2", "task-3"), order);
    }

    @Test
    void placesDependencyBeforeDependentTask() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow");

        workflowDefinition.addTask(task("task-1"));
        workflowDefinition.addTask(task("task-2"));
        workflowDefinition.addTask(task("task-3"));

        workflowDefinition.addDependency("task-1", "task-3");
        workflowDefinition.addDependency("task-2", "task-3");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflowDefinition);

        assertTrue(order.indexOf("task-1") < order.indexOf("task-3"));
        assertTrue(order.indexOf("task-2") < order.indexOf("task-3"));
    }

    @Test
    void throwsWhenWorkflowHasCycle() {
        WorkflowDefinition workflowDefinition = new WorkflowDefinition("workflow");

        workflowDefinition.addTask(task("task-1"));
        workflowDefinition.addTask(task("task-2"));

        workflowDefinition.addDependency("task-1", "task-2");
        workflowDefinition.addDependency("task-2", "task-1");

        TopologicalSorter sorter = new TopologicalSorter();

        assertThrows(IllegalArgumentException.class, () -> sorter.sort(workflowDefinition));
    }

    private TaskDefinition task(String id) {
        return new TaskDefinition(
                id,
                "test",
                Map.of(),
                RetryPolicy.none()
        );
    }
}