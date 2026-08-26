package workflow.engine.execution;

public interface TaskAttemptExecutor<I, O> {
    TaskAttemptResult<O> execute(I input, TaskExecutionContext context);
}