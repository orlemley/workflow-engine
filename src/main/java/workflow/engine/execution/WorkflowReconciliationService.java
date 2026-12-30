package workflow.engine.execution;

import workflow.engine.state.ExecutionStateManager;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class WorkflowReconciliationService implements AutoCloseable {
    private final String schedulerId;
    private final Duration schedulerLeaseDuration;
    private final ExecutionStateManager executionStateManager;
    private final WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final ScheduledExecutorService scheduledExecutorService;

    private boolean started;
    private final Set<String> pendingRecoveryWorkflowRunIds = new HashSet<>();

    public WorkflowReconciliationService(String schedulerId, Duration schedulerLeaseDuration, ExecutionStateManager executionStateManager, WorkflowAdvanceDispatcher workflowAdvanceDispatcher, WorkflowWakeUpService workflowWakeUpService, ScheduledExecutorService scheduledExecutorService) {
        if (schedulerId == null || schedulerId.isBlank()) {
            throw new IllegalArgumentException("Scheduler id cannot be null or blank");
        }

        if (schedulerLeaseDuration == null) {
            throw new IllegalArgumentException("Scheduler lease duration cannot be null");
        }

        if (executionStateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (scheduledExecutorService == null) {
            throw new IllegalArgumentException("Scheduled executor service cannot be null");
        }

        this.schedulerId = schedulerId;
        this.schedulerLeaseDuration = schedulerLeaseDuration;
        this.executionStateManager = executionStateManager;
        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
        this.workflowWakeUpService = workflowWakeUpService;
        this.scheduledExecutorService = scheduledExecutorService;
    }

    public synchronized void startReconciliation() {
        if (started) {
            return;
        }

        scheduledExecutorService.scheduleWithFixedDelay(
                () -> {
                    try {
                        reconcile();
                    } catch (Exception exception) {
                        System.err.println("Workflow reconciliation failed:");
                        exception.printStackTrace(System.err);
                    }
                },
                0,
                30,
                TimeUnit.SECONDS
        );

        started = true;
    }

    public void reconcile() {
        executionStateManager.renewWorkflowRunLeases(schedulerId, schedulerLeaseDuration);

        List<String> claimedWorkflowRunIds = executionStateManager.tryClaimExpiredWorkflowRuns(schedulerId, schedulerLeaseDuration, 25);

        pendingRecoveryWorkflowRunIds.addAll(claimedWorkflowRunIds);

        Iterator<String> iterator = pendingRecoveryWorkflowRunIds.iterator();

        while (iterator.hasNext()) {
            String workflowRunId = iterator.next();

            try {
                if (!(executionStateManager.leasesWorkflowRun(workflowRunId, schedulerId))) {
                    iterator.remove();
                    continue;
                }

                List<Instant> workflowRunWakeUpTimes = executionStateManager.getWorkflowWakeUpTimes(workflowRunId);

                for (Instant wakeUpTime : workflowRunWakeUpTimes) {
                    workflowWakeUpService.requestScheduledAdvance(workflowRunId, wakeUpTime);
                }

                workflowAdvanceDispatcher.requestAdvance(workflowRunId);

                iterator.remove();
            } catch (Exception exception) {
                System.err.println("Could not recover workflow run '" + workflowRunId + "':");
                exception.printStackTrace(System.err);
            }
        }
    }

    @Override
    public void close() {
        scheduledExecutorService.shutdownNow();
    }
}