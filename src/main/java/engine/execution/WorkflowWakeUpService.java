package engine.execution;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WorkflowWakeUpService {
    private final ScheduledExecutorService scheduledExecutorService;
    private final WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final Clock clock;

    public WorkflowWakeUpService(ScheduledExecutorService scheduledExecutorService, WorkflowAdvanceDispatcher workflowAdvanceDispatcher, Clock clock) {
        if (scheduledExecutorService == null) {
            throw new IllegalArgumentException("Scheduled execution service cannot be null");
        }

        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.scheduledExecutorService = scheduledExecutorService;
        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
        this.clock = clock;
    }

    public void requestScheduledAdvance(String workflowRunId, Instant wakeUpTime) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        if (wakeUpTime == null) {
            throw new IllegalArgumentException("Wake up time cannot be null");
        }

        long delayNanoseconds = Math.max(0, Duration.between(clock.instant(), wakeUpTime).toNanos());

        scheduledExecutorService.schedule(
                () -> workflowAdvanceDispatcher.requestAdvance(workflowRunId),
                delayNanoseconds,
                TimeUnit.NANOSECONDS
        );
    }
}