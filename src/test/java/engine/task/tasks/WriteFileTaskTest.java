package engine.task.tasks;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;

class WriteFileTaskTest {

    @TempDir
    Path tempDir;

    @Test
    void writesTextToNewFile() throws Exception {
        Path filePath = tempDir.resolve("result.txt");

        WriteFileTask task = new WriteFileTask(filePath, "result text", WriteMode.WRITE);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text", Files.readString(filePath));
    }

    @Test
    void createsParentDirectories() throws Exception {
        Path filePath = tempDir.resolve("results/result/result.txt");

        WriteFileTask task = new WriteFileTask(filePath, "result text", WriteMode.WRITE);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text", Files.readString(filePath));
    }

    @Test
    void overwriteModeReplacesExistingText() throws Exception {
        Path filePath = tempDir.resolve("result.txt");
        Files.writeString(filePath, "result text");

        WriteFileTask task = new WriteFileTask(filePath, "result text", WriteMode.WRITE);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text", Files.readString(filePath));
    }

    @Test
    void appendModeAddsToExistingText() throws Exception {
        Path filePath = tempDir.resolve("result.txt");
        Files.writeString(filePath, "result text 1");

        WriteFileTask task = new WriteFileTask(filePath, " result text 2", WriteMode.APPEND);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text 1 result text 2", Files.readString(filePath));
    }

    @Test
    void appendModeCreatesNewFile() throws Exception {
        Path filePath = tempDir.resolve("result.txt");

        WriteFileTask task = new WriteFileTask(filePath, "result text", WriteMode.APPEND);

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertTrue(Files.exists(filePath));
        assertEquals(filePath.toString(), result.getOutput());
        assertEquals("result text", Files.readString(filePath));
    }

    @Test
    void constructorThrowsWhenPathIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new WriteFileTask(null, "result text", WriteMode.WRITE));
    }

    @Test
    void constructorThrowsWhenTextIsNull() {
        Path filePath = tempDir.resolve("result.txt");

        assertThrows(IllegalArgumentException.class, () -> new WriteFileTask(filePath, null, WriteMode.WRITE));
    }

    @Test
    void constructorThrowsWhenModeIsNull() {
        Path filePath = tempDir.resolve("result.txt");

        assertThrows(IllegalArgumentException.class, () -> new WriteFileTask(filePath, "result text", null));
    }
}