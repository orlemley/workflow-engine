package workflow.engine.task.tasks.writefile;

import workflow.engine.task.tasks.WriteMode;

import java.nio.file.Path;

public class WriteFileTaskInput {
    private final Path path;
    private final String text;
    private final WriteMode mode;

    public WriteFileTaskInput(Path path, String text, WriteMode mode) {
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

    public Path getPath() {
        return path;
    }

    public String getText() {
        return text;
    }

    public WriteMode getMode() {
        return mode;
    }
}