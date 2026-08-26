package workflow.engine.execution;

import java.util.Map;
import org.junit.jupiter.api.Test;
import workflow.engine.execution.TaskExecutionResult;
import workflow.engine.execution.TaskStatus;

import static org.junit.jupiter.api.Assertions.*;

class TaskExecutionResultTest {
    @Test
    void createsSuccessfulResult() {
        Map<String, Object> output = Map.of("text", "example text");

        TaskExecutionResult result = TaskExecutionResult.success("task-1", output, 2);

        assertEquals("task-1", result.getTaskId());
        assertEquals(TaskStatus.SUCCEEDED, result.getStatus());
        assertSame(output, result.getOutput());
        assertEquals(2, result.getAttemptCount());
        assertNull(result.getError());
        assertNull(result.getMessage());
    }

    @Test
    void createsFailedResult() {
        RuntimeException error = new RuntimeException("example error");

        TaskExecutionResult result = TaskExecutionResult.failure("task-1", 3, error);

        assertEquals("task-1", result.getTaskId());
        assertEquals(TaskStatus.FAILED, result.getStatus());
        assertEquals(3, result.getAttemptCount());
        assertSame(error, result.getError());
        assertEquals("example error", result.getMessage());
        assertNull(result.getOutput());
    }

    @Test
    void createsSkippedResult() {
        TaskExecutionResult result = TaskExecutionResult.skipped("task-1", "dependency failed");

        assertEquals("task-1", result.getTaskId());
        assertEquals(TaskStatus.SKIPPED, result.getStatus());
        assertEquals(0, result.getAttemptCount());
        assertEquals("dependency failed", result.getMessage());
        assertNull(result.getOutput());
    }

    @Test
    void createsCancelledResult() {
        TaskExecutionResult result = TaskExecutionResult.cancelled("task-1", 2, "interrupted");

        assertEquals(TaskStatus.CANCELLED, result.getStatus());
        assertEquals(2, result.getAttemptCount());
        assertEquals("interrupted", result.getMessage());
    }
}