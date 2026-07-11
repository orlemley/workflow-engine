package engine.task.tasks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import engine.task.TaskContext;
import engine.task.TaskResult;
import engine.task.WorkflowTask;

public class ReadFileTask implements WorkflowTask {
    private final Path path;

    public ReadFileTask(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        this.path = path;
    }

    @Override
    public TaskResult execute(TaskContext context) {
        try {
            String text = Files.readString(path);

            return TaskResult.success(text, "Read file: " + path);
        } catch (IOException exception) {
            return TaskResult.failure("Could not read file: " + exception.getMessage());
        }
    }
}