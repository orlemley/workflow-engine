package engine.task;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.workflow.TaskDefinition;
import engine.task.tasks.PrintMessageTaskFactory;
import engine.policy.RetryPolicy;

class TaskRegistryTest {

    @Test
    void hasRegisteredReturnsTrueForRegisteredType() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        assertTrue(registry.hasRegistered("print.message"));
    }

    @Test
    void hasRegisteredReturnsFalseForUnknownType() {
        OldTaskRegistry registry = new OldTaskRegistry();

        assertFalse(registry.hasRegistered("unknown"));
    }

    @Test
    void createTaskUsesMatchingFactory() {
        OldTaskRegistry registry = new OldTaskRegistry();

        registry.register("print.message", new PrintMessageTaskFactory());

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "print.message",
                Map.of("message", "test"),
                RetryPolicy.none()
        );

        WorkflowTask task = registry.createTask(definition);

        assertNotNull(task);
    }

    @Test
    void createTaskThrowsForUnknownType() {
        OldTaskRegistry registry = new OldTaskRegistry();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "unknown",
                Map.of(),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> registry.createTask(definition));
    }
}