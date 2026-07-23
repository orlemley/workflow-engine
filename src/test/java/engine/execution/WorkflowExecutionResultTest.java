package engine.execution;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import engine.state.WorkflowState;
import engine.support.TestHelpers;

class WorkflowExecutionResultTest {
    @Test
    void succeedsWhenAllFinalResultsSucceededOrSkipped() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();
        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.success("task-1", Map.of(), 1));
        workflowState.markFinalState(TaskExecutionResult.skipped("task-2", "skipped but no cancelled or failed"));

        WorkflowExecutionResult workflowExecutionResult = WorkflowExecutionResult.from("workflow-1", workflowState);

        assertEquals(WorkflowStatus.SUCCEEDED, workflowExecutionResult.getWorkflowStatus());
        assertTrue(workflowExecutionResult.isSuccess());
    }

    @Test
    void failureTakesPrecedenceOverSuccess() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();
        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.failure("task-1", 1, new RuntimeException("failed")));
        workflowState.markReady("task-2");
        workflowState.markRunning("task-2");
        workflowState.markFinalState(TaskExecutionResult.success("task-2", Map.of(), 1));

        WorkflowExecutionResult result = WorkflowExecutionResult.from("workflow-1", workflowState);

        assertEquals(WorkflowStatus.FAILED, result.getWorkflowStatus());
        assertFalse(result.isSuccess());
    }

    @Test
    void cancellationTakesPrecedenceWhenPresent() {
        WorkflowState workflowState = TestHelpers.createTestWorkflowState();
        workflowState.markReady("task-1");
        workflowState.markRunning("task-1");
        workflowState.markFinalState(TaskExecutionResult.failure("task-1", 1, new RuntimeException("failed")));
        workflowState.markReady("task-2");
        workflowState.markRunning("task-2");
        workflowState.markFinalState(TaskExecutionResult.cancelled("task-2", 1, "cancelled"));

        WorkflowExecutionResult result = WorkflowExecutionResult.from("workflow-1", workflowState);

        assertEquals(WorkflowStatus.CANCELLED, result.getWorkflowStatus());
    }
}
