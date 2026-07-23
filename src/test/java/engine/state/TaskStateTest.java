package engine.state;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.execution.TaskStatus;

class TaskStateTest {
    @Test
    void convertsSucceededStatus() {
        assertEquals(TaskState.SUCCEEDED, TaskState.from(TaskStatus.SUCCEEDED));
    }

    @Test
    void convertsFailedStatus() {
        assertEquals(TaskState.FAILED, TaskState.from(TaskStatus.FAILED));
    }

    @Test
    void convertsSkippedStatus() {
        assertEquals(TaskState.SKIPPED, TaskState.from(TaskStatus.SKIPPED));
    }

    @Test
    void convertsCancelledStatus() {
        assertEquals(TaskState.CANCELLED, TaskState.from(TaskStatus.CANCELLED));
    }

    @Test
    void rejectsNullStatus() {
        assertThrows(IllegalArgumentException.class, () -> TaskState.from(null));
    }
}