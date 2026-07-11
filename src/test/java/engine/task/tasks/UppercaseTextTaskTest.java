package engine.task.tasks;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;

class UppercaseTextTaskTest {

    @Test
    void convertsTextToUppercase() {
        UppercaseTextTask task = new UppercaseTextTask("text");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("TEXT", result.getOutput());
        assertEquals("Converted text to uppercase", result.getMessage());
    }

    @Test
    void leavesAlreadyUppercaseTextUnchanged() {
        UppercaseTextTask task = new UppercaseTextTask("TEXT");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("TEXT", result.getOutput());
    }

    @Test
    void leavesBlankStringSame() {
        UppercaseTextTask task1 = new UppercaseTextTask("");
        UppercaseTextTask task2 = new UppercaseTextTask("   ");

        TaskResult result1 = task1.execute(new TaskContext());
        TaskResult result2 = task2.execute(new TaskContext());

        assertTrue(result1.isSuccess());
        assertTrue(result2.isSuccess());
        assertEquals("", result1.getOutput());
        assertEquals("   ", result2.getOutput());
    }

    @Test
    void preservesNumbersAndPunctuation() {
        UppercaseTextTask task = new UppercaseTextTask("text 123");
        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("TEXT 123", result.getOutput());
    }

    @Test
    void constructorThrowsWhenTextIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new UppercaseTextTask(null));
    }
}