package engine.task.tasks.writefile;

import java.util.Map;

import engine.execution.TaskOutputMapper;

public class WriteFileTaskOutputMapper implements TaskOutputMapper<WriteFileTaskOutput> {
    public Map<String, Object> map(WriteFileTaskOutput output) {
        return Map.of(
                "path", output.getPath().toString(),
                "text", output.getText(),
                "length", output.getLength()
        );
    }
}