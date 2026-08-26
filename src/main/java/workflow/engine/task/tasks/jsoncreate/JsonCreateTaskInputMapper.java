package workflow.engine.task.tasks.jsoncreate;

import java.util.Map;
import workflow.engine.execution.TaskInputMapper;

public class JsonCreateTaskInputMapper implements TaskInputMapper<JsonCreateTaskInput> {
    @Override
    public JsonCreateTaskInput map(Map<String, Object> resolvedInput) {
        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        Object value = resolvedInput.get("value");

        return new JsonCreateTaskInput(value);
    }
}