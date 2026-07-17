package engine.task.tasks;

import java.util.Map;
import engine.compilation.CompiledTaskInput;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.ObjectSchema;
import engine.compilation.value.StringSchema;
import engine.compilation.TaskCompilationContext;
import engine.compilation.TaskInputCompiler;
import engine.compilation.ValueCompiler;
import engine.workflow.TaskDefinition;

public class ReadFileTaskInputCompiler implements TaskInputCompiler {
    private final ValueCompiler valueCompiler;

    private static final ObjectSchema schema =
            ObjectSchema.strict(
                    Map.of(
                            "path", StringSchema.open(false)
                    ),
                    false
            );

    public ReadFileTaskInputCompiler(ValueCompiler valueCompiler) {
        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.valueCompiler = valueCompiler;
    }

    @Override
    public CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context) {
        ObjectValue input = (ObjectValue) valueCompiler.compile("input", definition.getConfig(), schema, context);

        return new CompiledTaskInput(input);
    }
}