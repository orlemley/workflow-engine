package engine.task.tasks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class WriteFileTask implements WorkflowTask {
    private final Path path;
    private final String text;
    private final WriteMode mode;

    public WriteFileTask(Path path, String text, WriteMode mode) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        if (mode == null) {
            throw new IllegalArgumentException("Mode cannot be null");
        }

        this.path = path;
        this.text = text;
        this.mode = mode;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        try {
            Path parent = path.getParent();

            if (parent != null) {
                Files.createDirectories(parent);
            }

            switch (mode) {
                case APPEND:
                    Files.writeString(path, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    break;
                case WRITE:
                    Files.writeString(path, text);
                    break;
                default:
                    return TaskResult.failure("Unrecognized write mode: " + mode);
            }

            return TaskResult.success(path.toString(), "Wrote file: " + path);
        } catch (IOException exception) {
            return TaskResult.failure("Could not write file: " + exception.getMessage());
        }
    }
}