package workflow.engine.task.tasks.httprequest;

import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.TaskCompilationContext;
import workflow.engine.compilation.TaskInputCompiler;
import workflow.engine.compilation.ValueCompiler;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.workflow.TaskDefinition;

import java.util.HashMap;
import java.util.Map;

public class HttpRequestTaskInputCompiler implements TaskInputCompiler {
    private final ObjectSchema schema;
    private final ValueCompiler valueCompiler;

    public HttpRequestTaskInputCompiler(ObjectSchema schema, ValueCompiler valueCompiler) {
        if (schema == null) {
            throw new IllegalArgumentException("Schema cannot be null");
        }

        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.schema = schema;
        this.valueCompiler = valueCompiler;
    }

    public CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context) {
        Map<String, Object> modifiedConfig = new HashMap<>(definition.getConfig());

        if (modifiedConfig.get("method") == null) {
            modifiedConfig.put("method", "GET");
        }

        if (modifiedConfig.get("headers") == null) {
            modifiedConfig.put("headers", Map.of());
        }

        if (modifiedConfig.get("timeoutMs") == null) {
            modifiedConfig.put("timeoutMs", 10_000);
        }

        ObjectValue input = (ObjectValue) valueCompiler.compile(definition.getId() + ".input", modifiedConfig, schema, context);

        return new CompiledTaskInput(input);
    }
}