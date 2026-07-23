package engine.task.tasks.readfile;

import java.util.Map;

public class ReadFileTaskOutputMapper {
    public Map<String, Object> map(ReadFileTaskOutput output) {
        return Map.of(
                "path", output.getPath().toString()
        );
    }
}