package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class SucceedTask implements WorkflowTask {
    private final String output;

    public SucceedTask(String output) {
        this.output = output;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        return TaskResult.success(output);
    }
}