package workflow.engine.task.tasks.writefile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;
import workflow.engine.task.tasks.WriteMode;
import workflow.engine.task.tasks.writefile.*;

class WriteFileTaskTest {
    @TempDir Path tempDir;

    @Test
    void mapsResolvedInput() {
        Path path = tempDir.resolve("file.txt");

        WriteFileTaskInput input = new WriteFileTaskInputMapper().map(
                Map.of(
                    "path", path.toString(),
                    "text", "example text",
                    "mode", "append"
        ));

        assertEquals(path, input.getPath());
        assertEquals("example text", input.getText());
        assertEquals(WriteMode.APPEND, input.getMode());
    }

    @Test
    void writesAndAppendsUtf8Text() throws Exception {
        Path path = tempDir.resolve("folder/file.txt");

        WriteFileTaskAttemptExecutor executor = new WriteFileTaskAttemptExecutor();

        TaskAttemptResult<WriteFileTaskOutput> taskAttemptResult1 = executor.execute(new WriteFileTaskInput(path, "é", WriteMode.WRITE), new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 1, "workflow-run-1:task-1"));
        TaskAttemptResult<WriteFileTaskOutput> taskAttemptResult2 = executor.execute(new WriteFileTaskInput(path, "é", WriteMode.APPEND), new TaskExecutionContext("workflow-run-1", "task-2", "attempt-1", 1, "workflow-run-1:task-2"));

        WriteFileTaskOutput output1 = taskAttemptResult1.getOutput();
        WriteFileTaskOutput output2 = taskAttemptResult2.getOutput();

        assertTrue(taskAttemptResult1.isSuccess());
        assertEquals(path, output1.getPath());
        assertEquals("é", output1.getText());
        assertEquals(2, output1.getLength());
        assertEquals(path, output2.getPath());
        assertEquals("é", output2.getText());
        assertEquals(2, output2.getLength());
        assertTrue(taskAttemptResult2.isSuccess());
        assertEquals("éé", Files.readString(path));
    }

    @Test
    void outputMapperMapsAllFields() {
        Path path = tempDir.resolve("file.txt");

        Map<String, Object> mappedOutput = new WriteFileTaskOutputMapper().map(new WriteFileTaskOutput(path, "example text", 12));

        assertEquals(Map.of("path", path.toString(), "text", "example text", "length", 12), mappedOutput);
    }

    @Test
    void rejectsIllegalModeString() {
        assertThrows(IllegalArgumentException.class, () -> new WriteFileTaskInputMapper().map(Map.of("path", "file.txt", "text", "example text", "mode", "delete")));
    }
}