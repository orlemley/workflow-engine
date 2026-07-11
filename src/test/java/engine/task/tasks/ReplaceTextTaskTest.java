package engine.task.tasks;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.task.TaskContext;
import engine.task.TaskResult;

class ReplaceTextTaskTest {

    @Test
    void replacesTargetTextWithReplacement() {
        ReplaceTextTask task = new ReplaceTextTask(
                "test text",
                "test",
                "example"
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("example text", result.getOutput());
        assertTrue(result.getMessage().contains("Replaced"));
        assertTrue(result.getMessage().contains("test"));
        assertTrue(result.getMessage().contains("example"));

    }

    @Test
    void replacesAllOccurrencesOfTargetText() {
        ReplaceTextTask task = new ReplaceTextTask(
                "test text test text test",
                "test",
                "example"
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("example text example text example", result.getOutput());
    }

    @Test
    void leavesTextUnchangedWhenTargetIsNotFound() {
        ReplaceTextTask task = new ReplaceTextTask(
                "test text",
                "not in text",
                "example"
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("test text", result.getOutput());
    }

    @Test
    void allowsReplacementToBeEmptyString() {
        ReplaceTextTask task = new ReplaceTextTask(
                "test text",
                "test ",
                ""
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("text", result.getOutput());
    }

    @Test
    void allowsTextToBeEmptyString() {
        ReplaceTextTask task = new ReplaceTextTask(
                "",
                "test",
                "example"
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("", result.getOutput());
    }

    @Test
    void treatsTargetAsPlainTextNotRegex() {
        ReplaceTextTask task = new ReplaceTextTask(
                "a.b a-b a.b",
                "a.b",
                "c"
        );

        TaskResult result = task.execute(new TaskContext());

        assertTrue(result.isSuccess());
        assertEquals("c a-b c", result.getOutput());
    }

    @Test
    void constructorThrowsWhenTextIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new ReplaceTextTask(null, "test", "example"));
    }

    @Test
    void constructorThrowsWhenTargetIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new ReplaceTextTask("test text", null, "example"));
    }

    @Test
    void constructorThrowsWhenTargetIsEmpty() {
        assertThrows(IllegalArgumentException.class, () -> new ReplaceTextTask("test text", "", "example"));
    }

    @Test
    void constructorThrowsWhenReplacementIsNull() {
        assertThrows(IllegalArgumentException.class, () -> new ReplaceTextTask("hello world", "target", null));
    }
}