package workflow.engine.task.tasks.httprequest;

import workflow.engine.execution.TaskOutputMapper;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class HttpRequestTaskOutputMapper implements TaskOutputMapper<HttpRequestTaskOutput> {
    @Override
    public Map<String, Object> map(HttpRequestTaskOutput output) {
        if (output == null) {
            throw new IllegalArgumentException("HTTP request task output cannot be null");
        }

        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("statusCode", output.getStatusCode());
        outputMap.put("body", output.getBody());
        outputMap.put("headers", output.getHeaders());

        return Collections.unmodifiableMap(outputMap);
    }
}