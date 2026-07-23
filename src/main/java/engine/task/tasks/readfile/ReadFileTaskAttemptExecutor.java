package engine.task.tasks.readfile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public class ReadFileTaskAttemptExecutor implements TaskAttemptExecutor<ReadFileTaskInput, ReadFileTaskOutput> {

    @Override
    public TaskAttemptResult<ReadFileTaskOutput> execute(ReadFileTaskInput input, TaskExecutionContext taskExecutionContext) {
        try {
            Path path = input.getPath();

            String text = Files.readString(path);

            return TaskAttemptResult.success(
                    new ReadFileTaskOutput(path)
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}