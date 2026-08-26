package workflow.engine.execution;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.TaskAttemptSnapshot;

public class AttemptLeaseController {
    private final ExecutionStateManager stateManager;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final String attemptId;
    private final String workerId;
    private final Duration leaseDuration;
    private long latestAttemptVersion;
    private Instant latestLeaseExpirationTime;
    private boolean stopped;
    private boolean ownershipLost;
    private ScheduledFuture<?> future;

    AttemptLeaseController(ExecutionStateManager stateManager, WorkflowWakeUpService workflowWakeUpService, TaskAttemptSnapshot taskAttemptSnapshot, Duration leaseDuration) {
        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (taskAttemptSnapshot == null) {
            throw new IllegalArgumentException("Task attempt snapshot cannot be null");
        }

        if (leaseDuration == null) {
            throw new IllegalArgumentException("Lease duration cannot be null");
        }

        if (leaseDuration.isNegative() || leaseDuration.isZero()) {
            throw new IllegalArgumentException("Lease duration cannot be negative or zero");
        }

        this.stateManager =stateManager;
        this.workflowWakeUpService = workflowWakeUpService;
        this.attemptId = taskAttemptSnapshot.getAttemptId();
        this.workerId = taskAttemptSnapshot.getWorkerId();
        this.leaseDuration = leaseDuration;
        this.latestAttemptVersion = taskAttemptSnapshot.getVersion();
        this.latestLeaseExpirationTime = taskAttemptSnapshot.getLeaseExpirationTime();
    }

    synchronized void setFuture(ScheduledFuture<?> future) {
        if (this.future != null) {
            throw new IllegalStateException("Heartbeat future already set");
        }

        if (future == null) {
            throw new IllegalArgumentException("Future cannot be null");
        }

        this.future = future;
    }

    synchronized void renew() {
        long expectedVersion;

        synchronized (this) {
            if (stopped || ownershipLost) {
                return;
            }

            expectedVersion = latestAttemptVersion;
        }

        Optional<TaskAttemptSnapshot> optionalAttemptLeaseRenewalResult = stateManager.tryRenewAttemptLease(attemptId, workerId, leaseDuration, expectedVersion);

        synchronized (this) {
            if (stopped) {
                return;
            }

            if (optionalAttemptLeaseRenewalResult.isPresent()) {
                TaskAttemptSnapshot attemptLeaseRenewalResult = optionalAttemptLeaseRenewalResult.get();

                workflowWakeUpService.requestScheduledAdvance(attemptLeaseRenewalResult.getWorkflowRunId(), attemptLeaseRenewalResult.getLeaseExpirationTime());
            } else {
                ownershipLost = true;
                stopped = true;

                if (future != null) {
                    future.cancel(false);
                }

                return;
            }

            TaskAttemptSnapshot taskAttemptSnapshot = optionalAttemptLeaseRenewalResult.get();

            latestAttemptVersion = taskAttemptSnapshot.getVersion();
            latestLeaseExpirationTime = taskAttemptSnapshot.getLeaseExpirationTime();
        }
    }

    public synchronized AttemptLeaseFinalResult stopAndGetFinalResult() {
        if (!(stopped)) {
            stopped = true;

            if (future != null) {
                future.cancel(false);
            }
        }

        return new AttemptLeaseFinalResult(ownershipLost, latestLeaseExpirationTime, latestAttemptVersion);
    }

    public synchronized long getLatestAttemptVersion() {
        return latestAttemptVersion;
    }

    public synchronized Instant getLatestLeaseExpirationTime() {
        return latestLeaseExpirationTime;
    }

    public synchronized boolean isOwnershipLost() {
        return ownershipLost;
    }
}