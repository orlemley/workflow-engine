package workflow.engine.execution;

import workflow.engine.state.WorkflowRunSnapshot;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

public class WorkflowAdvanceDispatcher implements AutoCloseable {
    private final ExecutorService executorService;
    private final TaskScheduler scheduler;
    private final TaskDispatcher taskDispatcher;
    private final ConcurrentMap<String, AdvanceState> statesByWorkflowRunId = new ConcurrentHashMap<>();

    public WorkflowAdvanceDispatcher(ExecutorService executorService, TaskScheduler scheduler, TaskDispatcher taskDispatcher) {
        if (executorService == null) {
            throw new IllegalArgumentException("Executor service cannot be null");
        }

        if (scheduler == null) {
            throw new IllegalArgumentException("Task scheduler cannot be null");
        }

        if (taskDispatcher == null) {
            throw new IllegalArgumentException("Task dispatcher cannot be null");
        }

        this.executorService = executorService;
        this.scheduler = scheduler;
        this.taskDispatcher = taskDispatcher;
    }

    public void requestAdvance(String workflowRunId) {
        if (workflowRunId == null || workflowRunId.isBlank()) {
            throw new IllegalArgumentException("Workflow run id cannot be null or blank");
        }

        AdvanceState state = statesByWorkflowRunId.computeIfAbsent(workflowRunId, x -> (new AdvanceState(false, false)));

        boolean shouldSubmit = false;

        synchronized (state) {
            state.setRequested(true);

            if (!(state.isRunning())) {
                state.setRunning(true);
                shouldSubmit = true;
            }
        }

        if (shouldSubmit) {
            try {
                executorService.execute(() -> runDrainLoop(workflowRunId, state));
            } catch (RejectedExecutionException exception) {
                synchronized (state) {
                    state.setRunning(false);
                }

                throw exception;
            }
        }
    }

    private void runDrainLoop(String workflowRunId, AdvanceState state) {
        try {
            while (true) {
                synchronized (state) {
                    state.setRequested(false);
                }

                WorkflowRunSnapshot workflowRunSnapshot = scheduler.advanceWorkflow(workflowRunId);

                if (workflowRunSnapshot.getWorkflowRunStatus().isTerminal()) {
                    synchronized (state) {
                        state.setRunning(false);
                        state.setRequested(false);
                    }

                    statesByWorkflowRunId.remove(workflowRunId, state);

                    return;
                }

                synchronized (state) {
                    if (!(state.isRequested())) {
                        state.setRunning(false);

                        return;
                    }
                }
            }
        } catch (RuntimeException exception) {
            synchronized (state) {
                state.setRunning(false);
            }

            throw exception;
        } finally {
            taskDispatcher.requestNextWaitingWorkflowAdvanceIfCapacityExists();
        }
    }

    @Override
    public void close() {
        executorService.shutdown();
    }

    private static class AdvanceState {
        private boolean running;
        private boolean requested;

        public AdvanceState(boolean running, boolean requested) {
            this.running = running;
            this.requested = requested;
        }

        public boolean isRunning() {
            return running;
        }

        public boolean isRequested() {
            return requested;
        }

        public void setRunning(boolean running) {
            this.running = running;
        }

        public void setRequested(boolean requested) {
            this.requested = requested;
        }
    }
}