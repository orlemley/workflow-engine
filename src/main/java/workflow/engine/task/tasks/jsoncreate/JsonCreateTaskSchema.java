package workflow.engine.task.tasks.jsoncreate;

import java.util.Map;
import workflow.engine.compilation.value.AnySchema;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.value.StringSchema;

public class JsonCreateTaskSchema {
    private static final ObjectSchema inputSchema = ObjectSchema.restricted(
            Map.of(
                    "value", AnySchema.open(false)
            ),
            false
    );

    private static final ObjectSchema outputSchema = ObjectSchema.restricted(
            Map.of(
                    "json", StringSchema.open(false)
            ),
            false
    );

    public static ObjectSchema getInputSchema() {
        return inputSchema;
    }

    public static ObjectSchema getOutputSchema() {
        return outputSchema;
    }
}