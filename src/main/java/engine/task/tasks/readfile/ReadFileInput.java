package engine.task.tasks.readfile;

import java.nio.file.Path;

public class ReadFileInput {
    private final Path path;

    public ReadFileInput(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        this.path = path;
    }

    public Path getPath() {
        return path;
    }
}