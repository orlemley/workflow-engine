package workflow.engine.support.implementations.basic;

import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

public class ExampleTaskAttemptExecutor implements TaskAttemptExecutor<ExampleTaskInput, ExampleTaskOutput> {
    @Override
    public TaskAttemptResult<ExampleTaskOutput> execute(ExampleTaskInput input, TaskExecutionContext context) {
        String outputString = input.getExampleInput() + " executed";

        ExampleTaskOutput output = new ExampleTaskOutput(outputString);

        return TaskAttemptResult.success(output);
    }
}