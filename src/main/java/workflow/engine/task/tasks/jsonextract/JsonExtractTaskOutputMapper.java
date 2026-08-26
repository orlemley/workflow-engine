package workflow.engine.task.tasks.jsonextract;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import workflow.engine.execution.TaskOutputMapper;

public class JsonExtractTaskOutputMapper implements TaskOutputMapper<JsonExtractTaskOutput> {
    public Map<String, Object> map(JsonExtractTaskOutput output) {
        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("value", output.getValue());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}