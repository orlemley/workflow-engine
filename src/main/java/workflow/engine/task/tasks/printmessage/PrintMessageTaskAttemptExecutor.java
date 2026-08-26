package workflow.engine.task.tasks.printmessage;

import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

public class PrintMessageTaskAttemptExecutor implements TaskAttemptExecutor<PrintMessageTaskInput, PrintMessageTaskOutput> {

    @Override
    public TaskAttemptResult<PrintMessageTaskOutput> execute(PrintMessageTaskInput input, TaskExecutionContext taskExecutionContext) {
            String message = input.getMessage();

            System.out.println(message);

            return TaskAttemptResult.success(new PrintMessageTaskOutput(message));
    }
}