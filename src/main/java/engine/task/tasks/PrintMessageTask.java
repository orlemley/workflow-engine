package engine.task.tasks;

import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class PrintMessageTask implements WorkflowTask {
    private final String message;

    public PrintMessageTask(String message) {
        if (message == null) {
            throw new IllegalArgumentException("Message cannot be null");
        }

        this.message = message;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        System.out.println(message);
        return TaskResult.success(message, "Printed" + message);
    }
}