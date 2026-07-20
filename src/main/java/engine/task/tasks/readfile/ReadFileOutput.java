package engine.task.tasks.readfile;

import java.nio.file.Path;

public class ReadFileOutput {
    private final Path path;

    public ReadFileOutput(Path path) {
        if (path == null) {
            throw new IllegalArgumentException("Path cannot be null");
        }

        this.path = path;
    }

    public Path getPath() {
        return path;
    }
}