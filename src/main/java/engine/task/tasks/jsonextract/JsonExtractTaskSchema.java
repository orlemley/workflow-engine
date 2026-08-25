package engine.task.tasks.jsonextract;

import java.util.Map;
import engine.compilation.value.AnySchema;
import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;

public class JsonExtractTaskSchema {
    private static final ObjectSchema inputSchema = ObjectSchema.restricted(
            Map.of(
                    "json", StringSchema.open(false),
                    "path", StringSchema.open(false)
            ),
            false
    );

    private static final ObjectSchema outputSchema = ObjectSchema.restricted(
            Map.of(
                    "value", AnySchema.open(false)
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
