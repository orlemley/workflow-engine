package workflow.engine.task.tasks.writefile;

import java.nio.file.Path;

public class WriteFileTaskOutput {
    private final Path path;
    private final String text;
    private final int length;

    public WriteFileTaskOutput(Path path, String text, int length) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        if (length < 0) {
            throw new IllegalArgumentException("Length cannot be less than 0");
        }

        this.path = path;
        this.text = text;
        this.length = length;
    }

    public Path getPath() {
        return path;
    }

    public String getText() {
        return text;
    }

    public int getLength() {
        return length;
    }
}