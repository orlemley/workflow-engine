package engine.task.tasks.readfile;

import engine.execution.TaskOutputMapper;

import java.util.Map;

public class ReadFileTaskOutputMapper implements TaskOutputMapper<ReadFileTaskOutput> {
    public Map<String, Object> map(ReadFileTaskOutput output) {
        return Map.of(
                "path", output.getPath().toString()
        );
    }
}