package workflow.engine.task.tasks.httprequest;

import workflow.engine.compilation.value.AnySchema;
import workflow.engine.compilation.value.IntegerSchema;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.value.StringSchema;

import java.util.Map;

public class HttpRequestTaskSchema {
    public static final ObjectSchema inputSchema = ObjectSchema.restricted(
            Map.of(
                    "method", StringSchema.open(false),
                    "url", StringSchema.open(false),
                    "headers", ObjectSchema.open(Map.of(), StringSchema.open(true), true),
                    "body", StringSchema.open(true),
                    "timeoutMs", IntegerSchema.open(false)
            ),
            false
    );

    public static final ObjectSchema outputSchema = ObjectSchema.restricted(
            Map.of(
                    "statusCode", IntegerSchema.open(false),
                    "body", StringSchema.open(false),
                    "headers", AnySchema.open(false)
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