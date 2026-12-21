package workflow.engine.execution;

import workflow.engine.execution.TaskScheduler;
import workflow.engine.execution.WorkflowAdvanceDispatcher;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.engine.state.WorkflowRunStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowAdvanceDispatcherTest {
    private ExecutorService executorService;
    private TaskScheduler scheduler;
    private TaskDispatcher taskDispatcher;

    @BeforeEach
    void setUp() {
        executorService = mock(ExecutorService.class);
        scheduler = mock(TaskScheduler.class);
        taskDispatcher = mock(TaskDispatcher.class);
    }

    @Test
    void submitsWorkflowAdvance() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(any(Runnable.class));
    }

    @Test
    void submittedWorkAdvancesWorkflow() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        WorkflowRunSnapshot runningWorkflowRun = createRunningWorkflowRun();

        when(scheduler.advanceWorkflow("workflow-run-1")).thenReturn(runningWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        verify(scheduler).advanceWorkflow("workflow-run-1");
        verify(taskDispatcher).requestNextWaitingWorkflowAdvanceIfCapacityExists();
    }

    @Test
    void doesNotSubmitDuplicateAdvanceForSameWorkflow() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");
        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService, times(1)).execute(any(Runnable.class));
    }

    @Test
    void advancesAgainWhenRequestedWhileRunning() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        WorkflowRunSnapshot runningWorkflowRun = createRunningWorkflowRun();

        // This basically mocks an example case where a first advanceWorkflow() call generates a second one but then that second one doesn't generate a third one
        // This is not behavior that necessarily happens whenever advanceWorkflow() is called. It's just a rough example of something that could happen if one call schedules another call for while the first one is still running
        when(scheduler.advanceWorkflow("workflow-run-1")).thenAnswer(
                invocation -> {
                    workflowAdvanceDispatcher.requestAdvance("workflow-run-1");
                    return runningWorkflowRun;
                }
        ).thenReturn(runningWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        // Advance state should have its requested flag marked true after the drain loop marked the first requested flag false, so the drain loop continue after its first pass instead of stopping and end up calling advanceWorkflow() again
        verify(scheduler, times(2)).advanceWorkflow("workflow-run-1");

        // Both workflowAdvance() calls happen in the same call to runDrainLoop()
        verify(executorService, times(1)).execute(any(Runnable.class));
        verify(taskDispatcher, times(1)).requestNextWaitingWorkflowAdvanceIfCapacityExists();
    }

    @Test
    void submitsAgainAfterPreviousAdvanceFinishes() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        WorkflowRunSnapshot runningWorkflowRun = createRunningWorkflowRun();
        when(scheduler.advanceWorkflow("workflow-run-1")).thenReturn(runningWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService, times(2)).execute(any(Runnable.class));
    }

    @Test
    void allowsNewStateAfterWorkflowBecomesTerminal() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        WorkflowRunSnapshot succeededWorkflowRun = createSucceededWorkflowRun();
        when(scheduler.advanceWorkflow("workflow-run-1")).thenReturn(succeededWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        verify(taskDispatcher).requestNextWaitingWorkflowAdvanceIfCapacityExists();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService, times(2)).execute(any(Runnable.class));
    }

    @Test
    void submitsAdvancesForDifferentWorkflows() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");
        workflowAdvanceDispatcher.requestAdvance("workflow-run-2");

        verify(executorService, times(2)).execute(any(Runnable.class));
    }

    @Test
    void advancesDifferentWorkflowRunsIndependently() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        WorkflowRunSnapshot runningWorkflowRun = createRunningWorkflowRun();
        when(scheduler.advanceWorkflow(anyString())).thenReturn(runningWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");
        workflowAdvanceDispatcher.requestAdvance("workflow-run-2");

        verify(executorService, times(2)).execute(runnableCaptor.capture());

        List<Runnable> runnables = runnableCaptor.getAllValues();

        runnables.get(0).run();
        runnables.get(1).run();

        verify(scheduler).advanceWorkflow("workflow-run-1");
        verify(scheduler).advanceWorkflow("workflow-run-2");
    }

    @Test
    void allowsAnotherRequestAfterExecutorRejectsAdvance() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        doThrow(new RejectedExecutionException()).doNothing().when(executorService).execute(any(Runnable.class));

        assertThrows(RejectedExecutionException.class, () -> workflowAdvanceDispatcher.requestAdvance("workflow-run-1"));

        verifyNoInteractions(taskDispatcher);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService, times(2)).execute(any(Runnable.class));
    }

    @Test
    void allowsAnotherRequestAfterSchedulerThrows() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        when(scheduler.advanceWorkflow("workflow-run-1")).thenThrow(new RuntimeException("scheduler failure"));

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        assertThrows(RuntimeException.class, () -> runnableCaptor.getValue().run());

        verify(taskDispatcher).requestNextWaitingWorkflowAdvanceIfCapacityExists();

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService, times(2)).execute(any(Runnable.class));
    }

    @Test
    void doesNotAdvanceAgainAfterWorkflowBecomesTerminal() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        AtomicInteger callCount = new AtomicInteger();

        WorkflowRunSnapshot succeededWorkflowRun = createSucceededWorkflowRun();

        when(scheduler.advanceWorkflow("workflow-run-1")).thenAnswer(
                invocation -> {
                    workflowAdvanceDispatcher.requestAdvance("workflow-run-1");
                    return succeededWorkflowRun;
                }
        ).thenReturn(succeededWorkflowRun);

        workflowAdvanceDispatcher.requestAdvance("workflow-run-1");

        verify(executorService).execute(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        verify(scheduler, times(1)).advanceWorkflow("workflow-run-1");
    }

    @Test
    void closeShutsDownExecutor() {
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = createWorkflowAdvanceDispatcher();

        workflowAdvanceDispatcher.close();

        verify(executorService).shutdown();
    }

    private WorkflowAdvanceDispatcher createWorkflowAdvanceDispatcher() {
        return new WorkflowAdvanceDispatcher(executorService, scheduler, taskDispatcher);
    }

    private WorkflowRunSnapshot createRunningWorkflowRun() {
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.RUNNING);

        return workflowRun;
    }

    private WorkflowRunSnapshot createSucceededWorkflowRun() {
        WorkflowRunSnapshot workflowRun = mock(WorkflowRunSnapshot.class);
        when(workflowRun.getWorkflowRunStatus()).thenReturn(WorkflowRunStatus.SUCCEEDED);

        return workflowRun;
    }
}