package engine.support.implementations.failthensucceed;

import engine.compilation.CompiledTaskInput;
import engine.compilation.value.ObjectValue;
import engine.compilation.value.ObjectSchema;
import engine.compilation.TaskCompilationContext;
import engine.compilation.TaskInputCompiler;
import engine.compilation.ValueCompiler;
import engine.workflow.TaskDefinition;

public class ExampleFailThenSucceedTaskInputCompiler implements TaskInputCompiler {
    private final ObjectSchema schema;
    private final ValueCompiler valueCompiler;

    public ExampleFailThenSucceedTaskInputCompiler(ObjectSchema schema, ValueCompiler valueCompiler) {
        if (schema == null) {
            throw new IllegalArgumentException("Schema cannot be null");
        }

        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.schema = schema;
        this.valueCompiler = valueCompiler;
    }

    @Override
    public CompiledTaskInput compileInput(TaskDefinition definition, TaskCompilationContext context) {
        if (definition == null) {
            throw new IllegalArgumentException("Task definition cannot be null");
        }

        String taskId = definition.getId();

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        ObjectValue input = (ObjectValue) valueCompiler.compile(taskId + ".input", definition.getConfig(), schema, context);

        return new CompiledTaskInput(input);
    }
}