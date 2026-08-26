package workflow.engine.execution;

import org.junit.jupiter.api.Test;
import workflow.engine.execution.TaskExecutionContext;

import static org.junit.jupiter.api.Assertions.*;

class TaskExecutionContextTest {
    @Test
    void storesFields() {
        TaskExecutionContext context = new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 2, "workflow-run-1:task-1");

        assertEquals("workflow-run-1", context.getWorkflowRunId());
        assertEquals("task-1", context.getTaskId());
        assertEquals("attempt-1", context.getAttemptId());
        assertEquals(2, context.getAttemptNumber());
        assertEquals("workflow-run-1:task-1", context.getIdempotencyKey());
    }

    @Test
    void throwsIfNullWorkflowRunId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext(null, "task-1", "attempt-1", 2, "workflow-run-1:task-1"));

        assertEquals("Workflow run id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankWorkflowRunId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext(" ", "task-1", "attempt-1", 2, "workflow-run-1:task-1"));

        assertEquals("Workflow run id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfNullTaskId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", null, "attempt-1", 2, "workflow-run-1:task-1"));

        assertEquals("Task id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankTaskId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", " ", "attempt-1", 2, "workflow-run-1:task-1"));

        assertEquals("Task id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfNullAttemptId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", "task-1", null, 2, "workflow-run-1:task-1"));

        assertEquals("Attempt id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankAttemptId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", "task-1", " ", 2, "workflow-run-1:task-1"));

        assertEquals("Attempt id cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfAttemptLessThanOne() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 0, "workflow-run-1:task-1"));

        assertEquals("Attempt cannot be less than 1", exception.getMessage());
    }

    @Test
    void throwsIfNullIdempotencyKey() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 2, null));

        assertEquals("Idempotency key cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankIdempotencyKey() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new TaskExecutionContext("workflow-run-1", "task-1", "attempt-1", 2, " "));

        assertEquals("Idempotency key cannot be null or blank", exception.getMessage());
    }
}