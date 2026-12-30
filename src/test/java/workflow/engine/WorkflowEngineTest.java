package workflow.engine;

import workflow.engine.WorkflowEngine;
import workflow.engine.WorkflowEngineCloseables;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.WorkflowCompiler;
import workflow.engine.execution.AttemptHeartbeatService;
import workflow.engine.execution.TaskDispatcher;
import workflow.engine.execution.WorkflowAdvanceDispatcher;
import workflow.engine.execution.WorkflowWakeUpService;
import workflow.engine.execution.WorkflowReconciliationService;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WorkflowEngineTest {
    private WorkflowCompiler workflowCompiler;
    private ExecutionStateManager stateManager;
    private WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private WorkflowWakeUpService workflowWakeUpService;
    private TaskDispatcher taskDispatcher;
    private AttemptHeartbeatService attemptHeartbeatService;
    private ScheduledExecutorService scheduledExecutorService;
    private Clock clock;
    private WorkflowEngine workflowEngine;

    @BeforeEach
    void setUp() {
        workflowCompiler = mock(WorkflowCompiler.class);
        stateManager = mock(ExecutionStateManager.class);
        workflowAdvanceDispatcher = mock(WorkflowAdvanceDispatcher.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        taskDispatcher = mock(TaskDispatcher.class);
        attemptHeartbeatService = mock(AttemptHeartbeatService.class);
        scheduledExecutorService = mock(ScheduledExecutorService.class);
        clock = mock(Clock.class);
        WorkflowReconciliationService workflowReconciliationService = mock(WorkflowReconciliationService.class);
        WorkflowEngineCloseables closeables = new WorkflowEngineCloseables(workflowAdvanceDispatcher, taskDispatcher, scheduledExecutorService, workflowReconciliationService);
        workflowEngine = new WorkflowEngine(workflowCompiler, stateManager, workflowAdvanceDispatcher, workflowWakeUpService, workflowReconciliationService, closeables, clock, "scheduler-1", Duration.ofMinutes(3));
    }

    @Test
    void compileUsesWorkflowCompiler() {
        WorkflowDefinition workflowDefinition = mock(WorkflowDefinition.class);

        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        when(workflowCompiler.compile(workflowDefinition)).thenReturn(compiledWorkflow);

        CompiledWorkflow resultCompiledWorkflow = workflowEngine.compile(workflowDefinition);

        assertSame(compiledWorkflow, resultCompiledWorkflow);

        verify(workflowCompiler).compile(workflowDefinition);
    }

    @Test
    void submitWorkflowCompilesWorkflowDefinition() {
        WorkflowDefinition workflowDefinition = mock(WorkflowDefinition.class);
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(workflowCompiler.compile(workflowDefinition)).thenReturn(compiledWorkflow);
        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        workflowEngine.submitWorkflow(workflowDefinition);

        verify(workflowCompiler).compile(workflowDefinition);
        verify(stateManager).storeCompiledWorkflow("workflow-1", null, compiledWorkflow);
    }

    @Test
    void submitCompiledWorkflowStoresCompiledWorkflow() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        workflowEngine.submitCompiledWorkflow(compiledWorkflow);

        verify(stateManager).storeCompiledWorkflow("workflow-1", null, compiledWorkflow);
    }

    @Test
    void submitCompiledWorkflowCreatesWorkflowRun() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        String workflowRunId = workflowEngine.submitCompiledWorkflow(compiledWorkflow);

        verify(stateManager).tryCreateWorkflowRun(workflowRunId, "compiled-workflow-1", "scheduler-1", Duration.ofMinutes(3));
    }

    @Test
    void submitCompiledWorkflowRequestsInitialAdvance() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        String workflowRunId = workflowEngine.submitCompiledWorkflow(compiledWorkflow);

        verify(workflowAdvanceDispatcher).requestAdvance(workflowRunId);
    }

    @Test
    void submitCompiledWorkflowUsesSameWorkflowRunIdForCreationAndAdvance() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        String workflowRunId = workflowEngine.submitCompiledWorkflow(compiledWorkflow);

        assertNotNull(workflowRunId);
        assertFalse(workflowRunId.isBlank());

        verify(stateManager).tryCreateWorkflowRun(workflowRunId, "compiled-workflow-1", "scheduler-1", Duration.ofMinutes(3));
        verify(workflowAdvanceDispatcher).requestAdvance(workflowRunId);
    }

    @Test
    void submitCompiledWorkflowDoesNotCompileWorkflow() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(workflowRun));

        workflowEngine.submitCompiledWorkflow(compiledWorkflow);

        verifyNoInteractions(workflowCompiler);
    }

    @Test
    void getRunReturnsWorkflowRun() {
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);

        when(stateManager.getWorkflowRun("workflow-run-1")).thenReturn(workflowRun);

        WorkflowRunSnapshot workflowEngineRun = workflowEngine.getRun("workflow-run-1");

        assertSame(workflowRun, workflowEngineRun);

        verify(stateManager).getWorkflowRun("workflow-run-1");
    }

    @Test
    void doesNotRequestAdvanceWhenWorkflowRunCannotBeCreated() {
        CompiledWorkflow compiledWorkflow = mock(CompiledWorkflow.class);

        CompiledWorkflowSnapshot compiledWorkflowSnapshot = mock(CompiledWorkflowSnapshot.class);

        when(compiledWorkflow.getId()).thenReturn("workflow-1");
        when(stateManager.storeCompiledWorkflow("workflow-1", null, compiledWorkflow)).thenReturn(compiledWorkflowSnapshot);
        when(compiledWorkflowSnapshot.getCompiledWorkflowId()).thenReturn("compiled-workflow-1");
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> workflowEngine.submitCompiledWorkflow(compiledWorkflow));

        verifyNoInteractions(workflowAdvanceDispatcher);
    }

    @Test
    void submitStoredCompiledWorkflowCreatesRun() {
        WorkflowRunSnapshot createdWorkflowRun = mock(WorkflowRunSnapshot.class);

        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(createdWorkflowRun));

        String workflowRunId = workflowEngine.submitStoredCompiledWorkflow("compiled-workflow-1");

        verify(stateManager).tryCreateWorkflowRun(workflowRunId, "compiled-workflow-1", "scheduler-1", Duration.ofMinutes(3));
    }

    @Test
    void submitStoredCompiledWorkflowRequestsInitialAdvance() {
        WorkflowRunSnapshot createdWorkflowRun = mock(WorkflowRunSnapshot.class);

        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(createdWorkflowRun));

        String workflowRunId = workflowEngine.submitStoredCompiledWorkflow("compiled-workflow-1");

        verify(workflowAdvanceDispatcher).requestAdvance(workflowRunId);
    }

    @Test
    void submitStoredCompiledWorkflowFailsWhenRunCannotBeCreated() {
        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.empty());

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> workflowEngine.submitStoredCompiledWorkflow("compiled-workflow-1"));

        assertEquals("Failed to create workflow run", exception.getMessage());

        verifyNoInteractions(workflowAdvanceDispatcher);
    }

    @Test
    void submitStoredCompiledWorkflowDoesNotStoreOrCompileWorkflow() {
        WorkflowRunSnapshot createdWorkflowRun = mock(WorkflowRunSnapshot.class);

        when(stateManager.tryCreateWorkflowRun(anyString(), eq("compiled-workflow-1"), eq("scheduler-1"), eq(Duration.ofMinutes(3)))).thenReturn(Optional.of(createdWorkflowRun));

        workflowEngine.submitStoredCompiledWorkflow("compiled-workflow-1");

        verifyNoInteractions(workflowCompiler);
        verify(stateManager, never()).storeCompiledWorkflow(anyString(), any(), any(CompiledWorkflow.class));
    }

    @Test
    void schedulesStartupWakeUps() {
        Instant firstWorkflowWakeUpTime = Instant.parse("2026-01-01T12:00:00Z");
        Instant secondWorkflowFirstWakeUpTime = Instant.parse("2026-01-01T12:00:10Z");
        Instant secondWorkflowSecondWakeUpTime = Instant.parse("2026-01-01T12:00:20Z");

        when(stateManager.getStartedWorkflowRunIds()).thenReturn(List.of("workflow-run-1", "workflow-run-2"));
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenReturn(List.of(firstWorkflowWakeUpTime));
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-2")).thenReturn(List.of(secondWorkflowFirstWakeUpTime, secondWorkflowSecondWakeUpTime));

        workflowEngine.scheduleStartupWakeUps();

        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", firstWorkflowWakeUpTime);
        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-2", secondWorkflowFirstWakeUpTime);
        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-2", secondWorkflowSecondWakeUpTime);
    }

    @Test
    void advancesStartedWorkflowRuns() {
        when(stateManager.getStartedWorkflowRunIds()).thenReturn(List.of("workflow-run-1", "workflow-run-2"));

        workflowEngine.advanceStartedWorkflowRuns();

        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");
        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-2");
    }

    @Test
    void closeClosesCloseables() {
        workflowEngine.close();

        verify(workflowAdvanceDispatcher).close();
        verify(taskDispatcher).close();
        verify(scheduledExecutorService).shutdownNow();
    }
}
