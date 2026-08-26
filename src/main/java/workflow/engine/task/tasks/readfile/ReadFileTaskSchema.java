package workflow.engine.task.tasks.readfile;

import java.util.Map;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.value.StringSchema;
import workflow.engine.compilation.value.IntegerSchema;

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