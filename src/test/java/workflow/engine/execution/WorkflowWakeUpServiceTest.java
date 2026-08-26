package workflow.engine.execution;

import workflow.engine.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WorkflowWakeUpServiceTest {
    private final Instant currentTime = Instant.parse("2026-01-01T12:00:00Z");
    private final MutableClock clock = new MutableClock(currentTime, ZoneOffset.UTC);
    private ScheduledExecutorService scheduledExecutorService;
    private WorkflowAdvanceDispatcher workflowAdvanceDispatcher;

    @BeforeEach
    void setUp() {
        scheduledExecutorService = mock(ScheduledExecutorService.class);
        workflowAdvanceDispatcher = mock(WorkflowAdvanceDispatcher.class);
    }

    @Test
    void schedulesFutureWorkflowAdvance() {
        WorkflowWakeUpService wakeUpService = createWakeUpService();

        Instant wakeUpTime = currentTime.plusSeconds(30);

        wakeUpService.requestScheduledAdvance("workflow-run-1", wakeUpTime);

        verify(scheduledExecutorService).schedule(any(Runnable.class), eq(Duration.ofSeconds(30).toNanos()), eq(TimeUnit.NANOSECONDS));
    }

    @Test
    void schedulesImmediateAdvanceAtCurrentTime() {
        WorkflowWakeUpService wakeUpService = createWakeUpService();

        wakeUpService.requestScheduledAdvance("workflow-run-1", currentTime);

        verify(scheduledExecutorService).schedule(any(Runnable.class), eq(0L), eq(TimeUnit.NANOSECONDS));
    }

    @Test
    void schedulesImmediateAdvanceForPastTime() {
        WorkflowWakeUpService wakeUpService = createWakeUpService();

        Instant wakeUpTime = currentTime.minusSeconds(10);

        wakeUpService.requestScheduledAdvance("workflow-run-1", wakeUpTime);

        verify(scheduledExecutorService).schedule(any(Runnable.class), eq(0L), eq(TimeUnit.NANOSECONDS));
    }

    @Test
    void scheduledWakeUpRequestsWorkflowAdvance() {
        WorkflowWakeUpService wakeUpService = createWakeUpService();

        ArgumentCaptor<Runnable> runnableCaptor = ArgumentCaptor.forClass(Runnable.class);

        ScheduledFuture<?> future = mock(ScheduledFuture.class);

        doReturn(future).when(scheduledExecutorService).schedule(runnableCaptor.capture(), anyLong(), any());

        wakeUpService.requestScheduledAdvance("workflow-run-1", currentTime.plusSeconds(30));

        Runnable scheduledOperation = runnableCaptor.getValue();

        scheduledOperation.run();

        verify(workflowAdvanceDispatcher).requestAdvance("workflow-run-1");
    }

    @Test
    void calculatesDelayFromCurrentClockTime() {
        WorkflowWakeUpService service = createWakeUpService();

        Instant wakeUpTime = currentTime.plusSeconds(30);

        clock.advanceSeconds(10);

        service.requestScheduledAdvance("workflow-run-1", wakeUpTime);

        verify(scheduledExecutorService).schedule(any(Runnable.class), eq(Duration.ofSeconds(20).toNanos()), eq(TimeUnit.NANOSECONDS));
    }

    private WorkflowWakeUpService createWakeUpService() {
        WorkflowWakeUpService workflowWakeUpService = new WorkflowWakeUpService(scheduledExecutorService, clock);

        workflowWakeUpService.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);

        return workflowWakeUpService;
    }
}