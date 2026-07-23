package engine.task.tasks.printmessage;

import java.io.IOException;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public class PrintMessageTaskAttemptExecutor implements TaskAttemptExecutor<PrintMessageTaskInput, PrintMessageTaskOutput> {

    @Override
    public TaskAttemptResult<PrintMessageTaskOutput> execute(PrintMessageTaskInput input, TaskExecutionContext taskExecutionContext) {
        try {
            String message = input.getMessage();

            System.out.println(message);

            return TaskAttemptResult.success(
                    new PrintMessageTaskOutput(message)
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}