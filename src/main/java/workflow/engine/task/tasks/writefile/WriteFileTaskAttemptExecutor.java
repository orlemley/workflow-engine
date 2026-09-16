package workflow.engine.task.tasks.writefile;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;
import workflow.engine.task.tasks.NonRetryableTaskException;
import workflow.engine.task.tasks.WriteMode;

public class WriteFileTaskAttemptExecutor implements TaskAttemptExecutor<WriteFileTaskInput, WriteFileTaskOutput> {

    @Override
    public TaskAttemptResult<WriteFileTaskOutput> execute(WriteFileTaskInput input, TaskExecutionContext taskExecutionContext) {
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
                    if (!(taskExecutionContext.getAttemptNumber() > 1)) {
                        Files.writeString(path, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    } else {
                        throw new NonRetryableTaskException("file.write task in APPEND mode cannot be safely executed more than once");
                    }

                    break;
                default:
                    throw new IllegalArgumentException("Input 'mode' has invalid value: " + mode);
            }

            return TaskAttemptResult.success(new WriteFileTaskOutput(path, text, text.getBytes(StandardCharsets.UTF_8).length)
            );
        } catch (IOException exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}