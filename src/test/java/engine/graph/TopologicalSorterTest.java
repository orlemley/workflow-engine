package engine.graph;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import engine.policy.RetryPolicy;
import engine.workflow.TaskDefinition;
import engine.workflow.Workflow;

class TopologicalSorterTest {

    @Test
    void sortsSingleDependencyInCorrectOrder() {
        Workflow workflow = new Workflow("workflow");

        workflow.addTask(task("task-1"));
        workflow.addTask(task("task-2"));

        workflow.addDependency("task-1", "task-2");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflow);

        assertEquals(List.of("task-1", "task-2"), order);
    }

    @Test
    void sortsChainInCorrectOrder() {
        Workflow workflow = new Workflow("workflow");

        workflow.addTask(task("task-1"));
        workflow.addTask(task("task-2"));
        workflow.addTask(task("task-3"));

        workflow.addDependency("task-1", "task-2");
        workflow.addDependency("task-2", "task-3");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflow);

        assertEquals(List.of("task-1", "task-2", "task-3"), order);
    }

    @Test
    void placesDependencyBeforeDependentTask() {
        Workflow workflow = new Workflow("workflow");

        workflow.addTask(task("task-1"));
        workflow.addTask(task("task-2"));
        workflow.addTask(task("task-3"));

        workflow.addDependency("task-1", "task-3");
        workflow.addDependency("task-2", "task-3");

        TopologicalSorter sorter = new TopologicalSorter();

        List<String> order = sorter.sort(workflow);

        assertTrue(order.indexOf("task-1") < order.indexOf("task-3"));
        assertTrue(order.indexOf("task-2") < order.indexOf("task-3"));
    }

    @Test
    void throwsWhenWorkflowHasCycle() {
        Workflow workflow = new Workflow("workflow");

        workflow.addTask(task("task-1"));
        workflow.addTask(task("task-2"));

        workflow.addDependency("task-1", "task-2");
        workflow.addDependency("task-2", "task-1");

        TopologicalSorter sorter = new TopologicalSorter();

        assertThrows(IllegalArgumentException.class, () -> sorter.sort(workflow));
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