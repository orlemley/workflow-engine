package workflow.engine.execution;

import workflow.engine.execution.AttemptLeaseController;
import workflow.engine.execution.AttemptLeaseFinalResult;
import workflow.engine.execution.WorkflowWakeUpService;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskAttemptSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AttemptLeaseControllerTest {

    private final Instant originalExpirationTime = Instant.parse("2026-01-01T12:00:30Z");
    private final Instant renewalExpirationTime = Instant.parse("2026-01-01T12:01:00Z");

    private ExecutionStateManager stateManager;
    private WorkflowWakeUpService workflowWakeUpService;
    private ScheduledFuture<?> future;
    private TaskAttemptSnapshot taskAttempt;

    @BeforeEach
    void setUp() {
        stateManager = mock(ExecutionStateManager.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        future = mock(ScheduledFuture.class);
        taskAttempt = mock(TaskAttemptSnapshot.class);

        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getWorkerId()).thenReturn("worker-1");
        when(taskAttempt.getVersion()).thenReturn(1L);
        when(taskAttempt.getLeaseExpirationTime()).thenReturn(originalExpirationTime);
    }

    @Test
    void startsWithAttemptLeaseState() {
        AttemptLeaseController controller = createController();

        assertEquals(1L, controller.getLatestAttemptVersion());
        assertEquals(originalExpirationTime, controller.getLatestLeaseExpirationTime());
        assertFalse(controller.isOwnershipLost());
    }

    @Test
    void renewsAttemptLease() {
        AttemptLeaseController leaseController = createController();

        TaskAttemptSnapshot renewedAttempt = createRenewedAttempt(2L, renewalExpirationTime);

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.of(renewedAttempt));

        leaseController.renew();

        verify(stateManager).tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L);

        assertEquals(2L, leaseController.getLatestAttemptVersion());
        assertEquals(renewalExpirationTime, leaseController.getLatestLeaseExpirationTime());
        assertFalse(leaseController.isOwnershipLost());
    }

    @Test
    void schedulesWakeUpAfterLeaseRenewal() {
        AttemptLeaseController leaseController = createController();

        TaskAttemptSnapshot renewedAttempt = createRenewedAttempt(2L, renewalExpirationTime);

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.of(renewedAttempt));

        leaseController.renew();

        verify(workflowWakeUpService).requestScheduledAdvance("workflow-run-1", renewalExpirationTime);
    }

    @Test
    void usesLatestVersionForNextRenewal() {
        AttemptLeaseController leaseController = createController();

        Instant secondRenewalExpirationTime = renewalExpirationTime.plusSeconds(30);

        TaskAttemptSnapshot firstRenewedAttempt = createRenewedAttempt(2L, renewalExpirationTime);
        TaskAttemptSnapshot secondRenewedAttempt = createRenewedAttempt(3L, secondRenewalExpirationTime);

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.of(firstRenewedAttempt));
        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 2L)).thenReturn(Optional.of(secondRenewedAttempt));

        leaseController.renew();
        leaseController.renew();

        verify(stateManager).tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L);
        verify(stateManager).tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 2L);

        assertEquals(3L, leaseController.getLatestAttemptVersion());
        assertEquals(secondRenewalExpirationTime, leaseController.getLatestLeaseExpirationTime());
    }

    @Test
    void marksOwnershipLostWhenRenewalFails() {
        AttemptLeaseController leaseController = createController();

        leaseController.setFuture(future);

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.empty());

        leaseController.renew();

        verify(future).cancel(false);

        assertTrue(leaseController.isOwnershipLost());
    }

    @Test
    void keepsLastLeaseStateWhenOwnershipIsLost() {
        AttemptLeaseController leaseController = createController();

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.empty());

        leaseController.renew();

        assertEquals(1L, leaseController.getLatestAttemptVersion());
        assertEquals(originalExpirationTime, leaseController.getLatestLeaseExpirationTime());
    }

    @Test
    void doesNotRenewAgainAfterOwnershipIsLost() {
        AttemptLeaseController leaseController = createController();

        when(stateManager.tryRenewAttemptLease(anyString(), anyString(), any(), anyLong())).thenReturn(Optional.empty());

        leaseController.renew();
        leaseController.renew();

        verify(stateManager, times(1)).tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L);
    }

    @Test
    void stopCancelsHeartbeatFuture() {
        AttemptLeaseController leaseController = createController();

        leaseController.setFuture(future);

        AttemptLeaseFinalResult attemptLeaseFinalResult = leaseController.stopAndGetFinalResult();

        verify(future).cancel(false);

        assertFalse(attemptLeaseFinalResult.isOwnershipLost());
        assertEquals(originalExpirationTime, attemptLeaseFinalResult.getLeaseExpirationTime());
        assertEquals(1L, attemptLeaseFinalResult.getAttemptVersion());
    }

    @Test
    void stopReturnsLatestLeaseState() {
        AttemptLeaseController leaseController = createController();

        TaskAttemptSnapshot renewedAttempt = createRenewedAttempt(2L, renewalExpirationTime);

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", Duration.ofSeconds(30), 1L)).thenReturn(Optional.of(renewedAttempt));

        leaseController.renew();

        AttemptLeaseFinalResult attemptLeaseFinalResult = leaseController.stopAndGetFinalResult();

        assertFalse(attemptLeaseFinalResult.isOwnershipLost());
        assertEquals(renewalExpirationTime, attemptLeaseFinalResult.getLeaseExpirationTime());
        assertEquals(2L, attemptLeaseFinalResult.getAttemptVersion());
    }

    @Test
    void stopIsIdempotent() {
        AttemptLeaseController leaseController = createController();

        leaseController.setFuture(future);

        AttemptLeaseFinalResult firstFinalResult = leaseController.stopAndGetFinalResult();

        AttemptLeaseFinalResult secondFinalResult = leaseController.stopAndGetFinalResult();

        verify(future, times(1)).cancel(false);

        assertEquals(firstFinalResult.isOwnershipLost(), secondFinalResult.isOwnershipLost());
        assertEquals(firstFinalResult.getLeaseExpirationTime(), secondFinalResult.getLeaseExpirationTime());
        assertEquals(firstFinalResult.getAttemptVersion(), secondFinalResult.getAttemptVersion());
    }

    @Test
    void doesNotRenewAfterStop() {
        AttemptLeaseController leaseController = createController();

        leaseController.stopAndGetFinalResult();
        leaseController.renew();

        verify(stateManager, never()).tryRenewAttemptLease(anyString(), anyString(), any(), anyLong());
    }

    @Test
    void stopReportsOwnershipLostAfterFailedRenewal() {
        AttemptLeaseController leaseController = createController();

        when(stateManager.tryRenewAttemptLease(anyString(), anyString(), any(), anyLong())).thenReturn(Optional.empty());

        leaseController.renew();

        AttemptLeaseFinalResult attemptLeaseFinalResult = leaseController.stopAndGetFinalResult();

        assertTrue(attemptLeaseFinalResult.isOwnershipLost());
        assertEquals(1L, attemptLeaseFinalResult.getAttemptVersion());
        assertEquals(originalExpirationTime, attemptLeaseFinalResult.getLeaseExpirationTime());
    }

    @Test
    void doesNotAllowHeartbeatFutureToBeSetTwice() {
        AttemptLeaseController leaseController = createController();

        ScheduledFuture<?> firstFuture = mock(ScheduledFuture.class);

        ScheduledFuture<?> secondFuture = mock(ScheduledFuture.class);

        leaseController.setFuture(firstFuture);

        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> leaseController.setFuture(secondFuture));

        assertTrue(exception.getMessage().contains("Heartbeat future already set"));
    }

    private AttemptLeaseController createController() {
        return new AttemptLeaseController(stateManager, workflowWakeUpService, taskAttempt, Duration.ofSeconds(30));
    }

    private TaskAttemptSnapshot createRenewedAttempt(long version, Instant leaseExpirationTime) {
        TaskAttemptSnapshot renewedAttempt = mock(TaskAttemptSnapshot.class);

        when(renewedAttempt.getAttemptId()).thenReturn("attempt-1");
        when(renewedAttempt.getWorkflowRunId()).thenReturn("workflow-run-1");
        when(renewedAttempt.getVersion()).thenReturn(version);
        when(renewedAttempt.getLeaseExpirationTime()).thenReturn(leaseExpirationTime);

        return renewedAttempt;
    }
}