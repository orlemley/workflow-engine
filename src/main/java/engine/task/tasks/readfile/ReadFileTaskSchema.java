package engine.task.tasks.readfile;

import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;

import java.util.Map;

public class ReadFileTaskSchema {
    private static final ObjectSchema inputSchema = ObjectSchema.strict(
            Map.of(
                    "patb", StringSchema.open(false)
            ),
            false
    );

    private static final ObjectSchema outputSchema = ObjectSchema.strict(
            Map.of(
                    "path", StringSchema.open(false)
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