package engine.task.tasks.readfile;

import java.nio.file.Path;

public class ReadFileTaskOutput {
    private final Path path;

    public ReadFileTaskOutput(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        this.path = path;
    }

    public Path getPath() {
        return path;
    }
}