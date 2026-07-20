package engine.task.tasks.readfile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.io.IOException;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public final class ReadFileTaskAttemptExecutor implements TaskAttemptExecutor<ReadFileInput> {

    @Override
    public <O> TaskAttemptResult<O> execute(ReadFileInput input, TaskExecutionContext taskExecutionContext) {
        try {
            Path path = input.getPath();

            String text = Files.readString(path);

            return TaskAttemptResult.success(
                    new ReadFileOutput(
                        path.toString()
                    )
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}