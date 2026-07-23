package engine.task.tasks.writefile;

import engine.compilation.value.IntegerSchema;
import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;

import java.util.Map;
import java.util.Set;

public class WriteFileTaskSchema {
    private static final ObjectSchema inputSchema = ObjectSchema.restricted(
            Map.of(
                    "path", StringSchema.open(false),
                    "text", StringSchema.open(false),
                    "mode", StringSchema.restricted(Set.of("write", "append"), true)
            ),
            false
    );

    private static final ObjectSchema outputSchema = ObjectSchema.restricted(
            Map.of(
                    "path", StringSchema.open(false),
                    "text", StringSchema.open(false),
                    "length", IntegerSchema.open(false)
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