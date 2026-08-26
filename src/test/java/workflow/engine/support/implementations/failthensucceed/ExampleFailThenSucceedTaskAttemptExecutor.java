package workflow.engine.support.implementations.failthensucceed;

import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

public class ExampleFailThenSucceedTaskAttemptExecutor implements TaskAttemptExecutor<ExampleFailThenSucceedTaskInput, ExampleFailThenSucceedTaskOutput> {
    @Override
    public TaskAttemptResult<ExampleFailThenSucceedTaskOutput> execute(ExampleFailThenSucceedTaskInput input, TaskExecutionContext context) {
        int failuresBeforeSuccess = input.getFailuresBeforeSuccess();

        int attempt = context.getAttemptNumber();

        if (attempt <= failuresBeforeSuccess) {
            return TaskAttemptResult.failure(new ExampleFailThenSucceedTaskException("Failed on attempt " + attempt + "; Would succeed on attempt " + (failuresBeforeSuccess + 1)));
        } else {
            String outputString = input.getExampleInput() + " executed";

            ExampleFailThenSucceedTaskOutput output = new ExampleFailThenSucceedTaskOutput(outputString);

            return TaskAttemptResult.success(output);
        }
    }
}