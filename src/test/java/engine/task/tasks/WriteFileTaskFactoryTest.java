package engine.task.tasks;

import java.util.Map;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import engine.policy.RetryPolicy;
import engine.task.WorkflowTask;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.workflow.TaskDefinition;

class WriteFileTaskFactoryTest {
    @TempDir
    Path tempDir;

    @Test
    void createsTaskWhenModeIsWrite() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", "task-products/result.txt",
                        "text", "result text",
                        "mode", "write"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void createsTaskWhenModeIsAppend() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", "task-products/result.txt",
                        "text", "result text",
                        "mode", "append"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        assertNotNull(task);
    }

    @Test
    void missingModeDefaultsToOverwrite() throws Exception {
        Path filePath = tempDir.resolve("result.txt");
        Files.writeString(filePath, "result text 1");

        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", filePath.toString(),
                        "text", "result text 2"
                ),
                RetryPolicy.none()
        );

        WorkflowTask task = factory.create(definition);

        TaskResult result = task.execute(new TaskContext());

        assertNotNull(task);
        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text 2", Files.readString(filePath));
    }

    @Test
    void throwsWhenPathIsMissing() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of("text", "result text"),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenPathIsNotString() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", 1,
                        "text", "result text"
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenContentIsMissing() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of("path", "task-products/result.txt"),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenContentIsNotString() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", "task-products/result.txt",
                        "text", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenModeIsNotString() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", "task-products/result.txt",
                        "text", "result text",
                        "mode", 1
                ),
                RetryPolicy.none()
        );

        assertThrows(IllegalArgumentException.class, () -> factory.create(definition));
    }

    @Test
    void throwsWhenModeIsUnknown() {
        WriteFileTaskFactory factory = new WriteFileTaskFactory();

        TaskDefinition definition = new TaskDefinition(
                "task-1",
                "file.write",
                Map.of(
                        "path", "task-products/result.txt",
                        "text", "result text",
                        "mode", "unknown mode"
                ),
                RetryPolicy.none()
        );

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> factory.create(definition));

        assertTrue(exception.getMessage().contains("file.write"));
        assertTrue(exception.getMessage().contains("mode"));
        assertTrue(exception.getMessage().contains("unknown mode"));
        assertTrue(exception.getMessage().contains("write"));
        assertTrue(exception.getMessage().contains("append"));
    }
}