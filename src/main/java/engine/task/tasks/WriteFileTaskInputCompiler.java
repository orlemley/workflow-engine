package engine.task.tasks;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import engine.compilation.CompiledTaskInput;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;
import engine.compilation.TaskCompilationContext;
import engine.compilation.TaskInputCompiler;
import engine.compilation.ValueCompiler;
import engine.workflow.TaskDefinition;

public class WriteFileTaskInputCompiler implements TaskInputCompiler {
    private final ValueCompiler valueCompiler;

    private static final ObjectSchema schema =
            ObjectSchema.strict(
                    Map.of(
                            "path", StringSchema.open(false),
                            "text", StringSchema.open(false),
                            "mode", StringSchema.restricted(Set.of("write", "append"), true)
                    ),
                    false
            );

    public WriteFileTaskInputCompiler(ValueCompiler valueCompiler) {
        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.valueCompiler = valueCompiler;
    }

    @Override
    public CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context) {
        Map<String, Object> modifiedConfig = new HashMap<>(definition.getConfig());

        if (modifiedConfig.get("mode") == null) {
            modifiedConfig.put("mode", "write");
        }

        ObjectValue input = (ObjectValue) valueCompiler.compile("input", modifiedConfig, schema, context);

        return new CompiledTaskInput(input);
    }
}