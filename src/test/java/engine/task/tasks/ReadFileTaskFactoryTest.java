package engine.task.tasks;

import engine.policy.RetryPolicy;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ReadFileTaskFactoryTest {

    @Test
    void createsTaskWithValidPath() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(
                        "path", "task-products/result.txt"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void throwsWhenPathIsMissing() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenPathIsNotString() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(
                        "path", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenPathIsBlank() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(
                        "path", "   "
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void exceptionMessageMentionsPathWhenPathIsMissing() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("path"));
    }

    @Test
    void exceptionMessageMentionsPathAndStringWhenPathHasWrongType() {
        ReadFileTaskFactory factory = new ReadFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.read",
                Map.of(
                        "path", 1
                ),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
        assertTrue(exception.getMessage().contains("path"));
        assertTrue(exception.getMessage().contains("string"));
    }
}