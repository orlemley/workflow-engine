package engine.task.tasks;

import java.util.List;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import engine.task.ConfigErrors;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class WriteFileTask implements WorkflowTask {
    private static final List<String> allowedModes = List.of("write", "append");
    private final Path path;
    private final String text;
    private final String mode;

    public WriteFileTask(Path path, String text, String mode) {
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
                case "write":
                    Files.writeString(path, text);
                    break;
                case "append":
                    Files.writeString(path, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                    break;
                default:
                    return TaskResult.failure(ConfigErrors.unrecognizedValueMessage("file.write", "mode", mode, allowedModes));
            }

            return TaskResult.success(path, "Wrote file: " + path);
        } catch (IOException exception) {
            return TaskResult.failure("Could not write file: " + exception.getMessage());
        }
    }
}