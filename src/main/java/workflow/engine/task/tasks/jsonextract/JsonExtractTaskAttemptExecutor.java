package workflow.engine.task.tasks.jsonextract;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import workflow.engine.execution.TaskAttemptExecutor;
import workflow.engine.execution.TaskAttemptResult;
import workflow.engine.execution.TaskExecutionContext;

public class JsonExtractTaskAttemptExecutor implements TaskAttemptExecutor<JsonExtractTaskInput, JsonExtractTaskOutput> {
    private final ObjectMapper objectMapper;

    public JsonExtractTaskAttemptExecutor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public TaskAttemptResult<JsonExtractTaskOutput> execute(JsonExtractTaskInput input, TaskExecutionContext context) {
        try {
            String path = input.getPath();
            JsonNode root = objectMapper.readTree(input.getJson());

            JsonNode current = root;

            for (String part : path.split("\\.")) {
                int openingBracketIndex = part.indexOf('[');

                if (openingBracketIndex == -1) {
                    Object value = objectMapper.convertValue(getField(current, part), Object.class);

                    return TaskAttemptResult.success(new JsonExtractTaskOutput(value));
                }

                String fieldName = part.substring(0, openingBracketIndex);

                JsonNode arrayNode;

                if (fieldName.isEmpty()) {
                    arrayNode = current;
                } else {
                    arrayNode = getField(current, fieldName);
                }

                if (!(arrayNode.isArray())) {
                    throw new IllegalArgumentException("'" + fieldName + "' is not an array");
                }

                int closingBracketIndex = part.indexOf(']', openingBracketIndex);

                if (closingBracketIndex == -1) {
                    throw new IllegalArgumentException("Invalid JSON path segment: " + part);
                }

                String indexString = part.substring(openingBracketIndex + 1, closingBracketIndex);

                int index;

                try {
                    index = Integer.parseInt(indexString);
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("Invalid array index: " + indexString);
                }

                JsonNode result = arrayNode.get(index);

                if (result == null) {
                    throw new IllegalArgumentException("Array index out of bounds: " + index);
                }

                if (current == null || current.isMissingNode()) {
                    throw new IllegalArgumentException("JSON path does not exist: " + path);
                }
            }

            Object value = objectMapper.convertValue(current, Object.class);

            return TaskAttemptResult.success(new JsonExtractTaskOutput(value));
        } catch (Exception exception) {
            return TaskAttemptResult.failure(exception);
        }
    }

    private JsonNode getField(JsonNode node, String fieldName) {
        if (!node.isObject()) {
            throw new IllegalArgumentException("Cannot access field '" + fieldName + "' on non-object JSON value");
        }

        JsonNode result = node.get(fieldName);

        if (result == null) {
            throw new IllegalArgumentException("JSON field does not exist: " + fieldName);
        }

        return result;
    }
}