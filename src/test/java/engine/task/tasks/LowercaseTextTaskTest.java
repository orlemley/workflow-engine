package engine.task.tasks;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;

class LowercaseTextTaskTest {

    @Test
    void convertsTextToLowercase() {
        LowercaseTextTask task = new LowercaseTextTask("TEXT");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("text", result.getOutput());
        assertEquals("Converted text to lowercase", result.getMessage());
    }

    @Test
    void leavesAlreadyLowercaseTextUnchanged() {
        LowercaseTextTask task = new LowercaseTextTask("text");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("text", result.getOutput());
    }

    @Test
    void leavesBlankStringSame() {
        LowercaseTextTask task1 = new LowercaseTextTask("");
        LowercaseTextTask task2 = new LowercaseTextTask("   ");

        TaskResult result1 = task1.execute(new TaskContext());
        TaskResult result2 = task2.execute(new TaskContext());

        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());
        assertEquals("", result1.getOutput());
        assertEquals("   ", result2.getOutput());
    }

    @Test
    void preservesNumbersAndPunctuation() {
        LowercaseTextTask task = new LowercaseTextTask("TEXT 123");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("text 123", result.getOutput());
    }

    @Test
    void constructorThrowsWhenTextIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new LowercaseTextTask(null));
    }
}