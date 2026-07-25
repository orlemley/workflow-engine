package engine.support.implementations.basic;

import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public class ExampleTaskAttemptExecutor implements TaskAttemptExecutor<ExampleTaskInput, ExampleTaskOutput> {
    @Override
    public TaskAttemptResult<ExampleTaskOutput> execute(ExampleTaskInput input, TaskExecutionContext context) {
        String outputString = input.getExampleInput() + " executed";

        ExampleTaskOutput output = new ExampleTaskOutput(outputString);

        return TaskAttemptResult.success(output);
    }
}