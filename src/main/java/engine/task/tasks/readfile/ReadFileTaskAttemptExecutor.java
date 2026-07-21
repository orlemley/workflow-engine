package engine.task.tasks.readfile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public class ReadFileTaskAttemptExecutor implements TaskAttemptExecutor<ReadFileInput, ReadFileOutput> {

    @Override
    public TaskAttemptResult<ReadFileOutput> execute(ReadFileInput input, TaskExecutionContext taskExecutionContext) {
        try {
            Path path = input.getPath();

            String text = Files.readString(path);

            return TaskAttemptResult.success(
                    new ReadFileOutput(path)
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}