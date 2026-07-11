package engine.task.tasks;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.WorkflowTask;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.workflow.TaskDefinition;


class UppercaseTextTaskFactoryTest {

    @Test
    void createsTaskWithValidText() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
                Map.of(
                        "text", "test text"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void createdTaskConvertsTextToUppercase() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
                Map.of(
                        "text", "test text"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);
        TaskResult result = task.execute(context);

        assertEquals("TEST TEXT", result.getOutput());
    }

    @Test
    void throwsWhenTextIsMissing() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
                Map.of(),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTextIsNotString() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
                Map.of(
                        "text", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void allowsEmptyString() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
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
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
                Map.of(),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("text"));
    }

    @Test
    void exceptionMessageMentionsTextAndStringWhenTextHasWrongType() {
        UppercaseTextTaskFactory factory = new UppercaseTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.uppercase",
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