package workflow.engine.task.tasks.jsonextract;

import java.util.Map;
import workflow.engine.execution.TaskInputMapper;

public class JsonExtractTaskInputMapper implements TaskInputMapper<JsonExtractTaskInput> {
    @Override
    public JsonExtractTaskInput map(Map<String, Object> resolvedInput) {
        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        Object rawJson = resolvedInput.get("json");
        Object rawPath = resolvedInput.get("path");

        if (!(rawJson instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'json' must contain a string");
        }

        if (!(rawPath instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'path' must contain a string");
        }

        String json = (String) rawJson;
        String path = (String) rawPath;

        return new JsonExtractTaskInput(json, path);
    }
}