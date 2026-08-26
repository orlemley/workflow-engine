package workflow.engine.resolution;

import workflow.engine.resolution.TaskOutputProvider;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.state.TaskRunStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TaskOutputProviderTest {
    private ExecutionStateManager stateManager;
    private TaskOutputProvider outputProvider;

    @BeforeEach
    void setUp() {
        stateManager = mock(ExecutionStateManager.class);
        outputProvider = new TaskOutputProvider(stateManager);
    }

    @Test
    void returnsOutputFromSucceededTask() {
        TaskRunSnapshot taskRun = mock(TaskRunSnapshot.class);

        when(taskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.SUCCEEDED);
        when(taskRun.getOutput()).thenReturn(Map.of("text", "example text"));
        when(stateManager.getTaskRun("workflow-run-1", "task-1")).thenReturn(taskRun);

        Map<String, Object> output = outputProvider.getOutput("workflow-run-1", "task-1");

        assertEquals(Map.of("text", "example text"), output);
    }

    @Test
    void rejectsOutputFromFailedTask() {
        TaskRunSnapshot taskRun = mock(TaskRunSnapshot.class);

        when(taskRun.getTaskRunStatus()).thenReturn(TaskRunStatus.FAILED);
        when(stateManager.getTaskRun("workflow-run-1", "task-1")).thenReturn(taskRun);

        assertThrows(IllegalStateException.class, () -> outputProvider.getOutput("workflow-run-1", "task-1"));
    }
}