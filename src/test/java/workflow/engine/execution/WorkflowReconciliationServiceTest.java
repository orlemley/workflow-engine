package workflow.engine.execution;

import workflow.engine.state.ExecutionStateManager;
import workflow.engine.support.ControllableScheduledExecutor;
import workflow.engine.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WorkflowReconciliationServiceTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock clock = new MutableClock(currentTime, ZoneOffset.UTC);
    private final String schedulerId = "scheduler-1";
    private final Duration schedulerLeaseDuration = Duration.ofMinutes(3);
    private ExecutionStateManager stateManager;
    private WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private WorkflowWakeUpService workflowWakeUpService;
    private ScheduledExecutorService scheduledExecutorService;

    @BeforeEach
    void setUp() {
        stateManager = mock(ExecutionStateManager.class);
        workflowAdvanceDispatcher = mock(WorkflowAdvanceDispatcher.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        scheduledExecutorService = mock(ScheduledExecutorService.class);

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of());
    }

    @Test
    void renewsLeasesBeforeClaimingExpiredWorkflowRuns() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        workflowReconciliationService.reconcile();

        InOrder order = inOrder(stateManager);

        order.verify(stateManager).renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration);
        order.verify(stateManager).tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25);
        verifyNoInteractions(workflowWakeUpService, workflowAdvanceDispatcher);
    }

    @Test
    void restoresWakeUpsAndAdvancesClaimedWorkflowRun() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        Instant firstWakeUpTime = currentTime.plusSeconds(10);
        Instant secondWakeUpTime = currentTime.plusSeconds(20);

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1"), List.of());
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenReturn(List.of(firstWakeUpTime, secondWakeUpTime));

        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();

        InOrder order = inOrder(workflowWakeUpService, workflowAdvanceDispatcher);

        order.verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", firstWakeUpTime);
        order.verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", secondWakeUpTime);
        order.verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");
        verify(stateManager, times(1)).getWorkflowWakeUpTimes("workflow-run-1");
        verify(workflowAdvanceDispatcher, times(1)).requestAdvance("workflow-run-1");
    }

    @Test
    void retriesRecoveryWhenGettingWakeUpTimesFails() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        Instant wakeUpTime = currentTime.plusSeconds(10);

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1"), List.of());
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1"))
                .thenThrow(new IllegalStateException("Example failure"))
                .thenReturn(List.of(wakeUpTime));

        assertDoesNotThrow(workflowReconciliationService::reconcile);
        verifyNoInteractions(workflowWakeUpService, workflowAdvanceDispatcher);

        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();

        verify(stateManager, times(2)).getWorkflowWakeUpTimes("workflow-run-1");
        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", wakeUpTime);
        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");
    }

    @Test
    void retriesRecoveryWhenSchedulingWakeUpFails() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        Instant firstWakeUpTime = currentTime.plusSeconds(10);
        Instant secondWakeUpTime = currentTime.plusSeconds(20);

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1"), List.of());
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenReturn(List.of(firstWakeUpTime, secondWakeUpTime));

        doThrow(new RejectedExecutionException("Example failure"))
                .doNothing()
                .when(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", secondWakeUpTime);

        assertDoesNotThrow(workflowReconciliationService::reconcile);
        verifyNoInteractions(workflowAdvanceDispatcher);

        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();

        verify(stateManager, times(2)).getWorkflowWakeUpTimes("workflow-run-1");
        verify(workflowWakeUpService, times(2)).requestScheduledAdvance("workflow-run-1", firstWakeUpTime);
        verify(workflowWakeUpService, times(2)).requestScheduledAdvance("workflow-run-1", secondWakeUpTime);
        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");
    }

    @Test
    void retriesRecoveryWhenRequestingAdvanceFails() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1"), List.of());
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenReturn(List.of());

        doThrow(new RejectedExecutionException("Example failure"))
                .doNothing()
                .when(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");

        assertDoesNotThrow(workflowReconciliationService::reconcile);

        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();

        verify(stateManager, times(2)).getWorkflowWakeUpTimes("workflow-run-1");
        verify(workflowAdvanceDispatcher, times(2)).requestAdvance("workflow-run-1");
    }

    @Test
    void recoversOtherWorkflowRunsWhenOneRecoveryFails() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1", "workflow-run-2"));
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true);
        when(stateManager.leasesWorkflowRun("workflow-run-2", schedulerId)).thenReturn(true);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenThrow(new IllegalStateException("Example failure"));
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-2")).thenReturn(List.of());

        assertDoesNotThrow(workflowReconciliationService::reconcile);

        verify(stateManager).getWorkflowWakeUpTimes("workflow-run-1");
        verify(workflowAdvanceDispatcher, never()).requestAdvance("workflow-run-1");
        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-2");
    }

    @Test
    void stopsRetryingRecoveryAfterLosingLease() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        when(stateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25)).thenReturn(List.of("workflow-run-1"), List.of());
        when(stateManager.leasesWorkflowRun("workflow-run-1", schedulerId)).thenReturn(true, false);
        when(stateManager.getWorkflowWakeUpTimes("workflow-run-1")).thenThrow(new IllegalStateException("Example failure"));

        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();
        workflowReconciliationService.reconcile();

        verify(stateManager, times(2)).leasesWorkflowRun("workflow-run-1", schedulerId);
        verify(stateManager, times(1)).getWorkflowWakeUpTimes("workflow-run-1");
        verifyNoInteractions(workflowWakeUpService, workflowAdvanceDispatcher);
    }

    @Test
    void schedulesImmediateReconciliationAndRepeatsAfterDelay() {
        ControllableScheduledExecutor scheduledExecutor = new ControllableScheduledExecutor(clock);
        scheduledExecutorService = scheduledExecutor;

        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        workflowReconciliationService.startReconciliation();

        verifyNoInteractions(stateManager);
        assertTrue(scheduledExecutor.runNextReadyTask());
        verify(stateManager, times(1)).renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration);

        clock.advanceSeconds(29);

        assertFalse(scheduledExecutor.runNextReadyTask());

        clock.advanceSeconds(1);

        assertTrue(scheduledExecutor.runNextReadyTask());
        verify(stateManager, times(2)).renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration);
    }

    @Test
    void doesNotStartReconciliationTwice() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        workflowReconciliationService.startReconciliation();
        workflowReconciliationService.startReconciliation();

        verify(scheduledExecutorService, times(1)).scheduleWithFixedDelay(any(Runnable.class), eq(0L), eq(30L), eq(TimeUnit.SECONDS));
    }

    @Test
    void allowsStartingAgainAfterSchedulingFails() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        doThrow(new RejectedExecutionException("Example failure"))
                .doReturn(null)
                .when(scheduledExecutorService).scheduleWithFixedDelay(any(Runnable.class), eq(0L), eq(30L), eq(TimeUnit.SECONDS));

        assertThrows(RejectedExecutionException.class, workflowReconciliationService::startReconciliation);
        assertDoesNotThrow(workflowReconciliationService::startReconciliation);

        workflowReconciliationService.startReconciliation();

        verify(scheduledExecutorService, times(2)).scheduleWithFixedDelay(any(Runnable.class), eq(0L), eq(30L), eq(TimeUnit.SECONDS));
    }

    @Test
    void continuesScheduledReconciliationAfterFailure() {
        ControllableScheduledExecutor scheduledExecutor = new ControllableScheduledExecutor(clock);
        scheduledExecutorService = scheduledExecutor;

        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        when(stateManager.renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration))
                .thenThrow(new IllegalStateException("Example failure"))
                .thenReturn(Set.of());

        workflowReconciliationService.startReconciliation();

        assertDoesNotThrow(() -> scheduledExecutor.runNextReadyTask());
        verify(stateManager, never()).tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25);

        clock.advanceSeconds(30);

        assertTrue(scheduledExecutor.runNextReadyTask());
        verify(stateManager, times(2)).renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration);
        verify(stateManager).tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25);
    }

    @Test
    void closeShutsDownScheduledExecutor() {
        WorkflowReconciliationService workflowReconciliationService = createReconciliationService();

        workflowReconciliationService.close();

        verify(scheduledExecutorService).shutdownNow();
    }

    private WorkflowReconciliationService createReconciliationService() {
        return new WorkflowReconciliationService(schedulerId, schedulerLeaseDuration, stateManager, workflowAdvanceDispatcher, workflowWakeUpService, scheduledExecutorService);
    }
}