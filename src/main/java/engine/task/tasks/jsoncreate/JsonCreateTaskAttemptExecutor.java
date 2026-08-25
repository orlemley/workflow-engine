package engine.task.tasks.jsoncreate;

import com.fasterxml.jackson.databind.ObjectMapper;
import engine.execution.TaskAttemptExecutor;
import engine.execution.TaskAttemptResult;
import engine.execution.TaskExecutionContext;

public class JsonCreateTaskAttemptExecutor implements TaskAttemptExecutor<JsonCreateTaskInput, JsonCreateTaskOutput> {
    private final ObjectMapper objectMapper;

    public JsonCreateTaskAttemptExecutor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public TaskAttemptResult<JsonCreateTaskOutput> execute(JsonCreateTaskInput input, TaskExecutionContext context) {
        try {
            String json = objectMapper.writeValueAsString(input.getValue());

            return TaskAttemptResult.success(new JsonCreateTaskOutput(json));
        } catch (Exception exception) {
            return TaskAttemptResult.failure(exception);
        }
    }
}