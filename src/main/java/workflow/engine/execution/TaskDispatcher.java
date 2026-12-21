package workflow.engine.execution;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.state.TaskAttemptSnapshotResult;

public class TaskDispatcher implements AutoCloseable {
    private final ExecutorService executorService;
    private final TaskWorker taskWorker;
    private volatile WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final Semaphore workerCapacity;
    private final Set<String> waitingWorkflowRunIds = new LinkedHashSet<>();

    public TaskDispatcher(ExecutorService executorService, TaskWorker taskWorker, int maxWorkers) {
        if (executorService == null) {
            throw new IllegalArgumentException("Executor service cannot be null");
        }

        if (taskWorker == null) {
            throw new IllegalArgumentException("Task worker cannot be null");
        }

        if (maxWorkers < 1) {
            throw new IllegalArgumentException("Max workers cannot be less than 1");
        }

        this.executorService = executorService;
        this.taskWorker = taskWorker;
        this.workerCapacity = new Semaphore(maxWorkers);
    }

    public synchronized Optional<DispatchReservation> tryReserve(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        boolean acquired = workerCapacity.tryAcquire();

        if (acquired) {
            waitingWorkflowRunIds.remove(workflowRunId);

            return Optional.of(new DispatchReservation());
        } else {
            waitingWorkflowRunIds.add(workflowRunId);

            return Optional.empty();
        }
    }

    private void releaseWorkerCapacity() {
        synchronized (this) {
            workerCapacity.release();
        }

        // Capacity should always exist at this point anyway
        requestNextWaitingWorkflowAdvanceIfCapacityExists();
    }

    public void requestNextWaitingWorkflowAdvanceIfCapacityExists() {
        String waitingWorkflowRunId = null;

        synchronized (this) {
            if (workerCapacity.availablePermits() == 0) {
                return;
            }

            Iterator<String> iterator = waitingWorkflowRunIds.iterator();

            if (iterator.hasNext()) {
                waitingWorkflowRunId = iterator.next();
                iterator.remove();
            }
        }

        if (waitingWorkflowRunId != null) {
            workflowAdvanceDispatcher.requestAdvance(waitingWorkflowRunId);
        }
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

    public void close() {
        executorService.shutdown();
    }

    private WorkflowAdvanceDispatcher getAdvanceRequester() {
        if (workflowAdvanceDispatcher == null) {
            throw new IllegalStateException("Advance requester has not been initialized");
        }

        return workflowAdvanceDispatcher;
    }

    public class DispatchReservation implements AutoCloseable {
        private boolean submitted;
        private boolean closed;

        public synchronized void dispatch(CompiledTask compiledTask, TaskAttemptSnapshotResult claimedTask) {
            if (workflowAdvanceDispatcher == null) {
                throw new IllegalStateException("Workflow advance dispatcher has not been set");
            }

            if (compiledTask == null) {
                throw new IllegalArgumentException("Compiled task cannot be null");
            }

            if (claimedTask == null) {
                throw new IllegalArgumentException("Claimed task attempt snapshot result cannot be null");
            }

            if (closed) {
                throw new IllegalStateException("Reservation is closed");
            }

            if (submitted) {
                throw new IllegalStateException("Reservation was already used");
            }

            try {
                executorService.submit(
                        () -> {
                            try {
                                taskWorker.executeClaimedTask(compiledTask, claimedTask);
                            } finally {
                                releaseWorkerCapacity();

                                workflowAdvanceDispatcher.requestAdvance(claimedTask.getTaskRunSnapshot().getWorkflowRunId());
                            }
                        }
                );
            } catch (RuntimeException exception) {
                releaseWorkerCapacity();

                submitted = false;
                closed = true;

                throw exception;
            }

            submitted = true;
        }

        @Override
        public synchronized void close() {
            if (closed) {
                return;
            }

            closed = true;

            if (!(submitted)) {
                releaseWorkerCapacity();
            }
        }
    }
}