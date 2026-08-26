package workflow.engine.task.tasks.readfile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import workflow.engine.execution.TaskOutputMapper;

public class ReadFileTaskOutputMapper implements TaskOutputMapper<ReadFileTaskOutput> {
    public Map<String, Object> map(ReadFileTaskOutput output) {
        LinkedHashMap<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("path", output.getPath().toString());
        outputMap.put("text", output.getText());
        outputMap.put("length", output.getLength());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}