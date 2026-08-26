package workflow.engine.task.tasks.jsoncreate;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import workflow.engine.execution.TaskOutputMapper;

public class JsonCreateTaskOutputMapper implements TaskOutputMapper<JsonCreateTaskOutput> {
    public Map<String, Object> map(JsonCreateTaskOutput output) {
        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("json", output.getJson());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}