package workflow.engine.execution;

import workflow.engine.execution.AttemptHeartbeatService;
import workflow.engine.execution.AttemptLeaseController;
import workflow.engine.execution.WorkflowWakeUpService;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskAttemptSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

public class AttemptHeartbeatServiceTest {
    private ExecutionStateManager stateManager;
    private WorkflowWakeUpService workflowWakeUpService;
    private ScheduledExecutorService schedulerService;
    private ScheduledFuture<?> future;
    private TaskAttemptSnapshot taskAttempt;
    private final Duration leaseDuration = Duration.ofSeconds(30);
    private final Duration renewalInterval = Duration.ofSeconds(10);

    @BeforeEach
    void setUp() {
        stateManager = mock(ExecutionStateManager.class);
        workflowWakeUpService = mock(WorkflowWakeUpService.class);
        schedulerService = mock(ScheduledExecutorService.class);
        future = mock(ScheduledFuture.class);
        taskAttempt = mock(TaskAttemptSnapshot.class);

        when(taskAttempt.getAttemptId()).thenReturn("attempt-1");
        when(taskAttempt.getWorkerId()).thenReturn("worker-1");
        when(taskAttempt.getVersion()).thenReturn(1L);
        when(taskAttempt.getLeaseExpirationTime()).thenReturn(Instant.parse("2026-01-01T12:00:30Z"));
    }

    @Test
    void schedulesAttemptHeartbeat() {
        AttemptHeartbeatService attemptHeartbeatService = createHeartbeatService();

        // thenReturn was giving me a wildcard capture problem and doReturn fixed it I guess because it gets run before when()
        doReturn(future).when(schedulerService).scheduleWithFixedDelay(any(Runnable.class), anyLong(), anyLong(), any());

        attemptHeartbeatService.start(taskAttempt);

        verify(schedulerService).scheduleWithFixedDelay(any(Runnable.class), eq(renewalInterval.toMillis()), eq(renewalInterval.toMillis()), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    void scheduledHeartbeatRenewsAttemptLease() {
        AttemptHeartbeatService service = createHeartbeatService();

        // The operation only exists as the argument attemptLeaseController::renew and I want to verify that the argument is correct
        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        doReturn(future).when(schedulerService).scheduleWithFixedDelay(runnableCaptor.capture(), anyLong(), anyLong(), any());

        when(stateManager.tryRenewAttemptLease("attempt-1", "worker-1", leaseDuration, 1L)).thenReturn(Optional.empty());

        service.start(taskAttempt);

        Runnable renewalOperation = runnableCaptor.getValue();

        renewalOperation.run();

        verify(stateManager).tryRenewAttemptLease("attempt-1", "worker-1", leaseDuration, 1L);
    }

    @Test
    void returnsAttemptLeaseController() {
        AttemptHeartbeatService service = createHeartbeatService();

        doReturn(future).when(schedulerService).scheduleWithFixedDelay(any(Runnable.class), anyLong(), anyLong(), any());

        AttemptLeaseController leaseController = service.start(taskAttempt);

        assertNotNull(leaseController);
        assertEquals(1L, leaseController.getLatestAttemptVersion());
        assertEquals(Instant.parse("2026-01-01T12:00:30Z"), leaseController.getLatestLeaseExpirationTime());
        assertFalse(leaseController.isOwnershipLost());
    }

    @Test
    void stoppingReturnedControllerCancelsHeartbeat() {
        AttemptHeartbeatService service = createHeartbeatService();

        doReturn(future).when(schedulerService).scheduleWithFixedDelay(any(Runnable.class), anyLong(), anyLong(), any());

        AttemptLeaseController leaseController = service.start(taskAttempt);

        leaseController.stopAndGetFinalResult();

        verify(future).cancel(false);
    }

    @Test
    void rejectsRenewalIntervalGreaterThanOrEqualToLeaseDuration() {
        assertThrows(IllegalArgumentException.class, () -> new AttemptHeartbeatService(stateManager, schedulerService, workflowWakeUpService, Duration.ofSeconds(30), Duration.ofSeconds(30)));
        assertThrows(IllegalArgumentException.class, () -> new AttemptHeartbeatService(stateManager, schedulerService, workflowWakeUpService, Duration.ofSeconds(30), Duration.ofSeconds(31)));
    }

    private AttemptHeartbeatService createHeartbeatService() {
        return new AttemptHeartbeatService(stateManager, schedulerService, workflowWakeUpService, leaseDuration, renewalInterval);
    }
}