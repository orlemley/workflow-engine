package engine.task.tasks.readfile;

import java.util.Map;
import engine.execution.TaskOutputMapper;

public class ReadFileTaskOutputMapper implements TaskOutputMapper<ReadFileTaskOutput> {
    public Map<String, Object> map(ReadFileTaskOutput output) {
        return Map.of(
                "path", output.getPath().toString(),
                "text", output.getText()
        );
    }
}