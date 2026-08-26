package workflow.engine.execution;

import org.junit.jupiter.api.Test;
import workflow.engine.execution.TaskAttemptResult;

import static org.junit.jupiter.api.Assertions.*;

class TaskAttemptResultTest {
    @Test
    void createsSuccessResult() {
        TaskAttemptResult<String> result = TaskAttemptResult.success("output");

        assertTrue(result.isSuccess());
        assertEquals("output", result.getOutput());
        assertNull(result.getError());
    }

    @Test
    void createsFailureResult() {
        RuntimeException error = new RuntimeException("error");

        TaskAttemptResult<String> result = TaskAttemptResult.failure(error);

        assertFalse(result.isSuccess());
        assertNull(result.getOutput());
        assertSame(error, result.getError());
    }

    @Test
    void successResultCannotContainError() {
        RuntimeException error = new RuntimeException("error");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskAttemptResult<>(true, "output", error));

        assertEquals("Successful result cannot contain an error", exception.getMessage());
    }

    @Test
    void successResultRequiresOutput() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskAttemptResult<String>(true, null, null));

        assertEquals("Output cannot be null when task attempt is success", exception.getMessage());
    }

    @Test
    void failedResultRequiresError() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskAttemptResult<String>(false, null, null));

        assertEquals("Failed result must contain an error", exception.getMessage());
    }
}