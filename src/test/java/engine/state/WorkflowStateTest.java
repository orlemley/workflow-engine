package engine.state;

import java.util.Map;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.execution.TaskExecutionResult;
import engine.support.TestHelpers;

class WorkflowStateTest {
    @Test
    void tasksStartAsPending() {
        WorkflowState state = new WorkflowState(TestHelpers.createTestWorkflow());

        assertEquals(TaskState.PENDING, state.getTaskState("task-1"));
        assertEquals(TaskState.PENDING, state.getTaskState("task-2"));
    }

    @Test
    void supportsNormalSucceededTransition() {
        WorkflowState state = new WorkflowState(TestHelpers.createTestWorkflow());

        state.markReady("task-1");
        assertEquals(TaskState.READY, state.getTaskState("task-1"));

        state.markRunning("task-1");
        assertEquals(TaskState.RUNNING, state.getTaskState("task-1"));

        TaskExecutionResult result = TaskExecutionResult.success("task-1", Map.of("number", 3), 1);

        state.markFinalState(result);
        assertEquals(TaskState.SUCCEEDED, state.getTaskState("task-1"));
    }

    @Test
    void cannotMarkPendingTaskRunning() {
        WorkflowState state = new WorkflowState(TestHelpers.createTestWorkflow());

        assertThrows(IllegalStateException.class, () -> state.markRunning("task-1"));
    }

    @Test
    void cannotMarkReadyTaskFinished() {
        WorkflowState state = new WorkflowState(TestHelpers.createTestWorkflow());

        state.markReady("task-1");

        TaskExecutionResult result = TaskExecutionResult.success("task-1", Map.of("number", 3), 1);

        assertThrows(IllegalStateException.class, () -> state.markFinalState(result));
    }

    @Test
    void throwsIfUnknownTaskId() {
        WorkflowState state = new WorkflowState(TestHelpers.createTestWorkflow());

        assertThrows(IllegalArgumentException.class, () -> state.getTaskState("unknown-task"));
    }
}