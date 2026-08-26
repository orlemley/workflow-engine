package workflow.engine.task.tasks.writefile;

import java.util.Map;
import java.nio.file.Path;
import java.nio.file.InvalidPathException;
import workflow.engine.execution.TaskInputMapper;
import workflow.engine.task.tasks.WriteMode;

public class WriteFileTaskInputMapper implements TaskInputMapper<WriteFileTaskInput> {

    @Override
    public WriteFileTaskInput map(Map<String, Object> resolvedInput) {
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

        Object rawText = resolvedInput.get("text");

        if (!(rawText instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'text' must contain a string");
        }

        String text = (String) rawText;

        Object rawMode = resolvedInput.get("mode");

        if (!(rawMode instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'mode' must contain a string");
        }

        String stringMode = (String) rawMode;

        WriteMode mode;

        switch(stringMode) {
            case "write":
                mode = WriteMode.WRITE;
                break;
            case "append":
                mode = WriteMode.APPEND;
                break;
            default:
                throw new IllegalArgumentException("Field 'mode' contains illegal value: " + stringMode);
        }

        return new WriteFileTaskInput(path, text, mode);
    }
}