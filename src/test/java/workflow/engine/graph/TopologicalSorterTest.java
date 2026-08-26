package workflow.engine.graph;

import java.util.List;
import java.util.Set;

import workflow.engine.graph.TopologicalSorter;
import workflow.engine.workflow.Dependency;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TopologicalSorterTest {
    private final TopologicalSorter sorter = new TopologicalSorter();

    @Test
    void sortsLinearDependencyChain() {
        Set<String> taskIds = Set.of("task-1", "task-2", "task-3");
        Set<Dependency> dependencies = Set.of(
                new Dependency("task-1", "task-2"),
                new Dependency("task-2", "task-3")
        );

        List<String> order = sorter.sort(taskIds, dependencies);

        assertEquals(List.of("task-1", "task-2", "task-3"), order);
    }

    @Test
    void putsPrerequisitesBeforeDependents() {
        Set<String> taskIds = Set.of("task-1", "task-2", "task-3", "task-4");
        Set<Dependency> dependencies = Set.of(
                new Dependency("task-1", "task-2"),
                new Dependency("task-1", "task-3"),
                new Dependency("task-2", "task-4"),
                new Dependency("task-3", "task-4")
        );

        List<String> order = sorter.sort(taskIds, dependencies);

        assertEquals(4, order.size());
        assertTrue(order.containsAll(List.of("task-1", "task-2", "task-3", "task-4")));
        assertTrue(order.indexOf("task-1") < order.indexOf("task-2"));
        assertTrue(order.indexOf("task-1") < order.indexOf("task-3"));
        assertTrue(order.indexOf("task-2") < order.indexOf("task-4"));
        assertTrue(order.indexOf("task-3") < order.indexOf("task-4"));
    }

    @Test
    void throwsIfCycle() {
        Set<String> taskIds = Set.of("task-1", "task-2", "task-3");
        Set<Dependency> dependencies = Set.of(
                new Dependency("task-1", "task-2"),
                new Dependency("task-2", "task-3"),
                new Dependency("task-3", "task-1")
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> sorter.sort(taskIds, dependencies));

        assertEquals("Workflow contains a cycle", exception.getMessage());
    }
}