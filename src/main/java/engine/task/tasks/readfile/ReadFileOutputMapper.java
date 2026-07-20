package engine.task.tasks.readfile;

import java.util.Map;

public class ReadFileOutputMapper {
    public Map<String, Object> map(ReadFileOutput output) {
        return Map.of(
                "path", output.getPath().toString()
        );
    }
}