package engine.task.tasks.writefile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;
import engine.task.tasks.WriteMode;

public class WriteFileTaskAttemptExecutor implements TaskAttemptExecutor<WriteFileInput, WriteFileOutput> {

    @Override
    public TaskAttemptResult<WriteFileOutput> execute(WriteFileInput input, TaskExecutionContext taskExecutionContext) {
        try {
            Path parent = input.getPath().getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            Path path = input.getPath();
            String text = input.getText();
            WriteMode mode = input.getMode();

            switch (mode) {
                case WRITE:
                    Files.writeString(path, text);
                    break;
                case APPEND:
                    Files.writeString(path, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    break;
                default:
                    throw new IllegalArgumentException("Input 'mode' has invalid value: " + mode);
            }

            return TaskAttemptResult.success(
                    new WriteFileOutput(
                            path,
                            text,
                            text.getBytes(StandardCharsets.UTF_8).length
                    )
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}