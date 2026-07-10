package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class SucceedTask implements WorkflowTask {
    private final String output;
    private final String message;

    public SucceedTask(String output, String message) {
        this.output = output;
        this.message = message;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        return TaskResult.success(output, message);
    }
}