package engine.execution;

import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import engine.state.ExecutionStateManager;
import engine.state.TaskAttemptSnapshot;

public class AttemptHeartbeatService implements AutoCloseable {
    private final ExecutionStateManager stateManager;
    private final ScheduledExecutorService schedulerService;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final Duration leaseDuration;
    private final Duration renewalInterval;

    public AttemptHeartbeatService(ExecutionStateManager stateManager, ScheduledExecutorService schedulerService, WorkflowWakeUpService workflowWakeUpService, Duration leaseDuration, Duration renewalInterval) {
        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (schedulerService == null) {
            throw new IllegalArgumentException("Scheduled executor service cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (leaseDuration == null) {
            throw new IllegalArgumentException("Lease duration cannot be null");
        }

        if (leaseDuration.isNegative() || leaseDuration.isZero()) {
            throw new IllegalArgumentException("Lease duration cannot be negative or zero");
        }

        if (renewalInterval == null) {
            throw new IllegalArgumentException("Lease renewal interval cannot be null");
        }

        if (renewalInterval.compareTo(leaseDuration) >= 0) {
            throw new IllegalArgumentException("Renewal interval must be shorter than lease duration");
        }

        this.stateManager = stateManager;
        this.schedulerService = schedulerService;
        this.workflowWakeUpService = workflowWakeUpService;
        this.leaseDuration = leaseDuration;
        this.renewalInterval = renewalInterval;
    }

    public AttemptLeaseController start(TaskAttemptSnapshot taskAttemptSnapshot) {
        AttemptLeaseController attemptLeaseController = new AttemptLeaseController(stateManager, workflowWakeUpService, taskAttemptSnapshot, leaseDuration);

        ScheduledFuture<?> future = schedulerService.scheduleWithFixedDelay(
                attemptLeaseController::renew,
                renewalInterval.toMillis(),
                renewalInterval.toMillis(),
                TimeUnit.MILLISECONDS
        );

        attemptLeaseController.setFuture(future);

        return attemptLeaseController;
    }

    @Override
    public void close() {
        schedulerService.shutdown();
    }
}