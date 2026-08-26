package workflow.engine.execution;

public interface TaskFailureClassifier<I> {
    public TaskFailure classify(I input, Throwable error, TaskExecutionContext context);
}