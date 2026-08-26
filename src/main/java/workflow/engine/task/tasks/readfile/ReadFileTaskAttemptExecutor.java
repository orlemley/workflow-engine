package workflow.engine.task.tasks.readfile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

public class ReadFileTaskAttemptExecutor implements TaskAttemptExecutor<ReadFileTaskInput, ReadFileTaskOutput> {

    @Override
    public TaskAttemptResult<ReadFileTaskOutput> execute(ReadFileTaskInput input, TaskExecutionContext taskExecutionContext) {
        try {
            Path path = input.getPath();

            String text = Files.readString(path);

            int length = text.length();

            return TaskAttemptResult.success(new ReadFileTaskOutput(path, text, length));
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}