package workflow.engine.state;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.execution.TaskStatus;
import workflow.engine.state.TaskRunStatus;

class TaskRunStatusTest {
    @Test
    void convertsSucceededStatus() {
        assertEquals(TaskRunStatus.SUCCEEDED, TaskRunStatus.from(TaskStatus.SUCCEEDED));
    }

    @Test
    void convertsFailedStatus() {
        assertEquals(TaskRunStatus.FAILED, TaskRunStatus.from(TaskStatus.FAILED));
    }

    @Test
    void convertsSkippedStatus() {
        assertEquals(TaskRunStatus.SKIPPED, TaskRunStatus.from(TaskStatus.SKIPPED));
    }

    @Test
    void convertsCancelledStatus() {
        assertEquals(TaskRunStatus.CANCELLED, TaskRunStatus.from(TaskStatus.CANCELLED));
    }

    @Test
    void rejectsNullStatus() {
        assertThrows(IllegalArgumentException.class, () -> TaskRunStatus.from(null));
    }
}