package workflow.engine;

import workflow.engine.execution.TaskDispatcher;
import workflow.engine.execution.WorkflowAdvanceDispatcher;

import java.util.concurrent.ScheduledExecutorService;

public class WorkflowEngineCloseables implements AutoCloseable{
    private final WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final TaskDispatcher taskDispatcher;
    private final ScheduledExecutorService scheduledExecutorService;

    public WorkflowEngineCloseables(WorkflowAdvanceDispatcher workflowAdvanceDispatcher, TaskDispatcher taskDispatcher, ScheduledExecutorService scheduledExecutorService) {
        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        if (taskDispatcher == null) {
            throw new IllegalArgumentException("Task dispatcher cannot be null");
        }

        if (scheduledExecutorService == null) {
            throw new IllegalArgumentException("Scheduled executor service cannot be null");
        }

        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
        this.taskDispatcher = taskDispatcher;
        this.scheduledExecutorService = scheduledExecutorService;
    }

    public WorkflowAdvanceDispatcher getWorkflowAdvanceDispatcher() {
        return workflowAdvanceDispatcher;
    }

    public TaskDispatcher getTaskDispatcher() {
        return taskDispatcher;
    }

    public ScheduledExecutorService getScheduledExecutorService() {
        return scheduledExecutorService;
    }

    @Override
    public void close() {
        workflowAdvanceDispatcher.close();
        taskDispatcher.close();
        scheduledExecutorService.shutdownNow();
    }
}
