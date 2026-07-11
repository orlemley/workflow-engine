package engine.task.tasks;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;

class ReadFileTaskTest {

    @TempDir
    Path tempDir;

    @Test
    void readsTextFromExistingFile() throws Exception {
        Path filePath = tempDir.resolve("result.txt");
        Files.writeString(filePath, "result text");

        ReadFileTask task = new ReadFileTask(filePath);
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("result text", result.getOutput());
        assertEquals("Read file: " + filePath, result.getMessage());
    }

    @Test
    void readsEmptyFileAsEmptyString() throws Exception {
        Path filePath = tempDir.resolve("result.txt");
        Files.writeString(filePath, "");

        ReadFileTask task = new ReadFileTask(filePath);
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("", result.getOutput());
        assertEquals("Read file: " + filePath, result.getMessage());
    }

    @Test
    void failsWhenFileDoesNotExist() {
        Path filePath = tempDir.resolve("result.txt");

        ReadFileTask task = new ReadFileTask(filePath);
        TaskResult result = task.execute(new TaskContext());

        assertFalse(result.isSuccess());
        assertNull(result.getOutput());
        assertTrue(result.getMessage().contains("Could not read file"));
    }

    @Test
    void failsWhenPathIsDirectory() throws Exception {
        Path directoryPath = tempDir.resolve("results");
        Files.createDirectories(directoryPath);

        ReadFileTask task = new ReadFileTask(directoryPath);
        TaskResult result = task.execute(new TaskContext());

        assertFalse(result.isSuccess());
        assertNull(result.getOutput());
        assertTrue(result.getMessage().contains("Could not read file"));
    }

    @Test
    void constructorThrowsWhenPathIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new ReadFileTask(null));
    }
}