package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class FailTask implements WorkflowTask {
    private final String message;

    public FailTask(String message) {
        this.message = message;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        return TaskResult.failure(message);
    }
}