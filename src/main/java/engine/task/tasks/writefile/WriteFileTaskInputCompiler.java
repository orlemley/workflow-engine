package engine.task.tasks.writefile;

import java.util.HashMap;
import java.util.Map;
import engine.compilation.CompiledTaskInput;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.ObjectSchema;
import engine.compilation.TaskCompilationContext;
import engine.compilation.TaskInputCompiler;
import engine.compilation.ValueCompiler;
import engine.workflow.TaskDefinition;

public class WriteFileTaskInputCompiler implements TaskInputCompiler {
    private final String taskId;
    private final ObjectSchema schema;
    private final ValueCompiler valueCompiler;

    public WriteFileTaskInputCompiler(String taskId, ObjectSchema schema, ValueCompiler valueCompiler) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Tsak id cannot be null or blank");
        }

        if (schema == null) {
            throw new IllegalArgumentException("Schema cannot be null");
        }

        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.taskId = taskId;
        this.schema = schema;
        this.valueCompiler = valueCompiler;
    }

    @Override
    public CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context) {
        Map<String, Object> modifiedConfig = new HashMap<>(definition.getConfig());

        if (modifiedConfig.get("mode") == null) {
            modifiedConfig.put("mode", "write");
        }

        ObjectValue input = (ObjectValue) valueCompiler.compile(taskId + ".input", modifiedConfig, schema, context);

        return new CompiledTaskInput(input);
    }
}