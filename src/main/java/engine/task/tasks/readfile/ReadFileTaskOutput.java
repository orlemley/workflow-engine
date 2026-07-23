package engine.task.tasks.readfile;

import java.nio.file.Path;

public class ReadFileTaskOutput {
    private final Path path;
    private final String text;

    public ReadFileTaskOutput(Path path, String text) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        if (text == null) {
            throw new IllegalArgumentException("Text cannot be null");
        }

        this.path = path;
        this.text = text;
    }

    public Path getPath() {
        return path;
    }

    public String getText() {
        return text;
    }
}