package engine.task.tasks;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.WorkflowTask;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.workflow.TaskDefinition;


class LowercaseTextTaskFactoryTest {

    @Test
    void createsTaskWithValidText() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(
                        "text", "TEST TEXT"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void createdTaskConvertsTextToLowercase() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(
                        "text", "TEST TEXT"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);
        TaskResult result = task.execute(context);

        assertEquals("test text", result.getOutput());
    }

    @Test
    void throwsWhenTextIsMissing() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTextIsNotString() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(
                        "text", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void allowsEmptyString() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(
                        "text", ""
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);
        TaskResult result = task.execute(context);

        assertEquals("", result.getOutput());
    }

    @Test
    void exceptionMessageMentionsTextWhenTextIsMissing() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("text"));
    }

    @Test
    void exceptionMessageMentionsTextAndStringWhenTextHasWrongType() {
        LowercaseTextTaskFactory factory = new LowercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.lowercase",
                Map.of(
                        "text", 1
                ),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("text"));
        assertTrue(exception.getMessage().contains("string"));
    }
}