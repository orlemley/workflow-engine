package engine.task;

public interface WorkflowTask {
    TaskResult execute(TaskContext context);
}