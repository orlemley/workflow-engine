package workflow.engine.execution;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WorkflowWakeUpService {
    private final ScheduledExecutorService scheduledExecutorService;
    private volatile WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final Clock clock;

    public WorkflowWakeUpService(ScheduledExecutorService scheduledExecutorService, Clock clock) {
        if (scheduledExecutorService == null) {
            throw new IllegalArgumentException("Scheduled execution service cannot be null");
        }

        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.scheduledExecutorService = scheduledExecutorService;
        this.clock = clock;
    }

    public void requestScheduledAdvance(String workflowRunId, Instant wakeUpTime) {
        if (workflowAdvanceDispatcher == null) {
            throw new IllegalStateException("Workflow advance dispatcher has not been set");
        }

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

    public synchronized void setWorkflowAdvanceDispatcher(WorkflowAdvanceDispatcher workflowAdvanceDispatcher) {
        if (this.workflowAdvanceDispatcher != null) {
            throw new IllegalStateException("Workflow advance dispatcher has already been set");
        }

        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
    }

    private WorkflowAdvanceDispatcher getAdvanceRequester() {
        if (workflowAdvanceDispatcher == null) {
            throw new IllegalStateException("Advance requester has not been initialized");
        }

        return workflowAdvanceDispatcher;
    }
}