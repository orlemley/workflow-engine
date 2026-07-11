package engine.task.tasks;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

class ReplaceTextTaskFactoryTest {

    @Test
    void createsTaskWithValidConfig() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void createdTaskReplacesTextCorrectly() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);
        TaskResult result = task.execute(context);

        assertTrue(result.isSuccess());
        assertEquals("example text", result.getOutput());
    }

    @Test
    void throwsWhenTextIsMissing() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTextIsNotString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", 1,
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTargetIsMissing() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTargetIsNotString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", 1,
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenTargetIsEmptyString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenReplacementIsMissing() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task 1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "test"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenReplacementIsNotString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "test",
                        "replacement", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void allowsEmptyReplacementString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "test ",
                        "replacement", ""
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);
        TaskResult result = task.execute(context);

        assertTrue(result.isSuccess());
        assertEquals("text", result.getOutput());
    }

    @Test
    void allowsEmptyTextString() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskContext context = new TaskContext();

        TaskDefinition definition1 = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "",
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        TaskDefinition definition2 = new TaskDefinition(
                "task-2",
                "text.replace",
                Map.of(
                        "text", "   ",
                        "target", "test",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task1 = factory.create(definition1);
        WorkflowTask task2 = factory.create(definition2);

        TaskResult result1 = task1.execute(context);
        TaskResult result2 = task2.execute(context);

        assertTrue(result1.isSuccess());
        assertEquals("", result1.getOutput());
        assertTrue(result2.isSuccess());
        assertEquals("   ", result2.getOutput());
    }

    @Test
    void exceptionMessageMentionsTargetWhenTargetIsEmpty() {
        ReplaceTextTaskFactory factory = new ReplaceTextTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "text.replace",
                Map.of(
                        "text", "test text",
                        "target", "",
                        "replacement", "example"
                ),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("target") || exception.getMessage().contains("Target"));
    }
}