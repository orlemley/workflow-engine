package workflow.engine.task.tasks.readfile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;
import workflow.engine.task.tasks.readfile.*;

class ReadFileTaskTest {
    @TempDir Path tempDir;

    @Test
    void mapsPath() {
        Path path = tempDir.resolve("file.txt");

        ReadFileTaskInput input = new ReadFileTaskInputMapper().map(Map.of("path", path.toString()));

        assertEquals(path, input.getPath());
    }

    @Test
    void succeedsForExistingFile() throws Exception {
        Path path = tempDir.resolve("file.txt");
        Files.writeString(path, "example text");

        TaskAttemptResult<ReadFileTaskOutput> result = new ReadFileTaskAttemptExecutor().execute(new ReadFileTaskInput(path), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));

        assertTrue(result.isSuccess());
        assertEquals(path, result.getOutput().getPath());
        assertEquals("example text", result.getOutput().getText());
        assertEquals(12, result.getOutput().getLength());
    }

    @Test
    void failsForMissingFile() {
        Path path = tempDir.resolve("file.txt");

        TaskAttemptResult<ReadFileTaskOutput> result = new ReadFileTaskAttemptExecutor().execute(new ReadFileTaskInput(path), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));

        assertFalse(result.isSuccess());
        assertNotNull(result.getError());
    }

    @Test
    void outputMapperMapsPath() {
        Path path = tempDir.resolve("file.txt");
        String text = "example text";
        int length = text.length();

        assertEquals(Map.of("path", path.toString(), "text", text, "length", length), new ReadFileTaskOutputMapper().map(new ReadFileTaskOutput(path, text, length)));
    }
}