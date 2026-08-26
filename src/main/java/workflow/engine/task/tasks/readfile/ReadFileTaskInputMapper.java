package workflow.engine.task.tasks.readfile;

import java.util.Map;
import java.nio.file.Path;
import java.nio.file.InvalidPathException;
import workflow.engine.execution.TaskInputMapper;

public class ReadFileTaskInputMapper implements TaskInputMapper<ReadFileTaskInput> {

    @Override
    public ReadFileTaskInput map(Map<String, Object> resolvedInput) {
        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        Object rawPath = resolvedInput.get("path");

        if (!(rawPath instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'path' must contain a string");
        }

        String stringPath = (String) rawPath;

        Path path;

        try {
            path = Path.of(stringPath);
        } catch (InvalidPathException exception) {
            throw new IllegalArgumentException("Resolved input 'path' is invalid: " + stringPath);
        }

        return new ReadFileTaskInput(path);
    }
}