package workflow.engine.execution;

import workflow.engine.compilation.CompiledTask;
import workflow.engine.execution.TaskDispatcher;
import workflow.engine.execution.TaskWorker;
import workflow.engine.execution.WorkflowAdvanceDispatcher;
import workflow.engine.state.TaskAttemptSnapshotResult;
import workflow.engine.state.TaskRunSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TaskDispatcherTest {
    private ExecutorService executorService;
    private TaskWorker taskWorker;
    private WorkflowAdvanceDispatcher workflowAdvanceDispatcher;

    @BeforeEach
    void setUp() {
        executorService = mock(ExecutorService.class);
        taskWorker = mock(TaskWorker.class);
        workflowAdvanceDispatcher = mock(WorkflowAdvanceDispatcher.class);
    }

    @Test
    void reservesWhenCapacityIsAvailable() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        Optional<TaskDispatcher.DispatchReservation> reservation = taskDispatcher.tryReserve();

        assertTrue(reservation.isPresent());
    }

    @Test
    void doesNotReserveWhenCapacityIsFull() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        Optional<TaskDispatcher.DispatchReservation> optionalFirstReservation = taskDispatcher.tryReserve();
        Optional<TaskDispatcher.DispatchReservation> optionalSecondReservation = taskDispatcher.tryReserve();

        assertTrue(optionalFirstReservation.isPresent());
        assertTrue(optionalSecondReservation.isEmpty());
    }

    @Test
    void dispatchesTaskExecution() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskRunSnapshot claimedTaskRun = mock(TaskRunSnapshot.class);

        when(claimedTask.getTaskRunSnapshot()).thenReturn(claimedTaskRun);
        when(claimedTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        reservation.dispatch(compiledTask, claimedTask);

        verify(executorService).submit(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        verify(taskWorker).executeClaimedTask(compiledTask, claimedTask);
    }

    @Test
    void dispatchesWorkflowAdvance() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskRunSnapshot claimedTaskRun = mock(TaskRunSnapshot.class);

        when(claimedTask.getTaskRunSnapshot()).thenReturn(claimedTaskRun);
        when(claimedTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        reservation.dispatch(compiledTask, claimedTask);

        verify(executorService).submit(runnableCaptor.capture());

        runnableCaptor.getValue().run();

        verify(workflowAdvanceDispatcher).requestAdvance(anyString());
    }

    @Test
    void releasesCapacityAfterTaskFinishes() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskRunSnapshot claimedTaskRun = mock(TaskRunSnapshot.class);

        when(claimedTask.getTaskRunSnapshot()).thenReturn(claimedTaskRun);
        when(claimedTaskRun.getWorkflowRunId()).thenReturn("workflow-run-1");

        TaskDispatcher.DispatchReservation firstReservation = taskDispatcher.tryReserve().orElseThrow();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        firstReservation.dispatch(compiledTask, claimedTask);

        verify(executorService).submit(runnableCaptor.capture());

        assertTrue(taskDispatcher.tryReserve().isEmpty());

        runnableCaptor.getValue().run();

        assertTrue(taskDispatcher.tryReserve().isPresent());
    }

    @Test
    void releasesCapacityWhenTaskExecutionThrows() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        reservation.dispatch(compiledTask, claimedTask);

        verify(executorService).submit(runnableCaptor.capture());

        doThrow(new RuntimeException("unexpected failure")).when(taskWorker).executeClaimedTask(compiledTask, claimedTask);

        assertThrows(RuntimeException.class, () -> runnableCaptor.getValue().run());

        assertTrue(taskDispatcher.tryReserve().isPresent());
    }

    @Test
    void releasesCapacityWhenExecutorRejectsTask() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        doThrow(new RejectedExecutionException()).when(executorService).submit(any(Runnable.class));

        assertThrows(RejectedExecutionException.class, () -> reservation.dispatch(compiledTask, claimedTask));

        assertTrue(taskDispatcher.tryReserve().isPresent());
    }

    @Test
    void reservationCanOnlyDispatchOnce() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        CompiledTask compiledTask = createCompiledTask();

        TaskAttemptSnapshotResult claimedTask = createClaimedTask();

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        reservation.dispatch(compiledTask, claimedTask);

        assertThrows(IllegalStateException.class, () -> reservation.dispatch(compiledTask, claimedTask));

        verify(executorService, times(1)).submit(any(Runnable.class));
    }

    @Test
    void reservesUpToConfiguredCapacity() {
        TaskDispatcher dispatcher = createDispatcher(2);

        Optional<TaskDispatcher.DispatchReservation> firstReservation = dispatcher.tryReserve();
        Optional<TaskDispatcher.DispatchReservation> secondReservation = dispatcher.tryReserve();
        Optional<TaskDispatcher.DispatchReservation> thirdReservation = dispatcher.tryReserve();

        assertTrue(firstReservation.isPresent());
        assertTrue(secondReservation.isPresent());
        assertTrue(thirdReservation.isEmpty());
    }

    @Test
    void releasesUnusedReservation() {
        TaskDispatcher taskDispatcher = createDispatcher(1);

        TaskDispatcher.DispatchReservation reservation = taskDispatcher.tryReserve().orElseThrow();

        assertTrue(taskDispatcher.tryReserve().isEmpty());

        reservation.close();

        assertTrue(taskDispatcher.tryReserve().isPresent());
    }

    @Test
    void releasingReservationIsIdempotent() {
        TaskDispatcher dispatcher = createDispatcher(1);

        TaskDispatcher.DispatchReservation reservation = dispatcher.tryReserve().orElseThrow();

        reservation.close();
        reservation.close();

        assertTrue(dispatcher.tryReserve().isPresent());
        assertTrue(dispatcher.tryReserve().isEmpty());
    }

    @Test
    void neverExceedsConfiguredCapacityAfterDifferentReleasePaths() {
        TaskDispatcher dispatcher = createDispatcher(1);

        TaskDispatcher.DispatchReservation firstReservation = dispatcher.tryReserve().orElseThrow();

        firstReservation.close();

        TaskDispatcher.DispatchReservation secondReservation = dispatcher.tryReserve().orElseThrow();

        assertTrue(dispatcher.tryReserve().isEmpty());

        secondReservation.close();

        assertTrue(dispatcher.tryReserve().isPresent());
    }

    private TaskDispatcher createDispatcher(int capacity) {
        TaskDispatcher taskDispatcher = new TaskDispatcher(executorService, taskWorker, capacity);

        taskDispatcher.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);

        return taskDispatcher;
    }

    private CompiledTask createCompiledTask() {
        return mock(CompiledTask.class);
    }

    private TaskAttemptSnapshotResult createClaimedTask() {
        return mock(TaskAttemptSnapshotResult.class);
    }
}