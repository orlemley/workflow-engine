package engine.execution;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TaskExecutionContextTest {

    @Test
    void storesTaskIdAndAttempt() {
        TaskExecutionContext context = new TaskExecutionContext("task-1", 2);

        assertEquals("task-1", context.getTaskId());
        assertEquals(2, context.getAttempt());
    }

    @Test
    void throwsIfNullTaskId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext(null, 2));

        assertEquals("Task id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankTaskId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("   ", 2));

        assertEquals("Task id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfAttemptLessThanOne() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("task-1", 0));

        assertEquals("Attempt cannot be less than 1", exception.getMessage());
    }
}