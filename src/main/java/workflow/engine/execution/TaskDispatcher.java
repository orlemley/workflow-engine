package workflow.engine.execution;

import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Semaphore;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.state.TaskAttemptSnapshotResult;

public class TaskDispatcher implements AutoCloseable {
    private final ExecutorService executorService;
    private final TaskWorker taskWorker;
    private volatile WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final Semaphore workerCapacity;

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

    public Optional<DispatchReservation> tryReserve() {
        boolean acquired = workerCapacity.tryAcquire();

        if (acquired) {
            return Optional.of(new DispatchReservation());
        } else {
            return Optional.empty();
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
                                workerCapacity.release();

                                workflowAdvanceDispatcher.requestAdvance(claimedTask.getTaskRunSnapshot().getWorkflowRunId());
                            }
                        }
                );
            } catch (RuntimeException exception) {
                workerCapacity.release();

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
                workerCapacity.release();
            }
        }
    }
}