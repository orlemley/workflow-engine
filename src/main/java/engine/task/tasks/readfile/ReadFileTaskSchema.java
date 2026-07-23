package engine.task.tasks.readfile;

import java.util.Map;
import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;

public class ReadFileTaskSchema {
    private static final ObjectSchema inputSchema = ObjectSchema.restricted(
            Map.of(
                    "path", StringSchema.open(false)
            ),
            false
    );

    private static final ObjectSchema outputSchema = ObjectSchema.restricted(
            Map.of(
                    "path", StringSchema.open(false),
                    "text", StringSchema.open(false)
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