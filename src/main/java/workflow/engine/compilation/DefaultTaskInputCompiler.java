package workflow.engine.compilation;

import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.workflow.TaskDefinition;

public class DefaultTaskInputCompiler implements TaskInputCompiler {
    private final ObjectSchema schema;
    private final ValueCompiler valueCompiler;

    public DefaultTaskInputCompiler(ObjectSchema schema, ValueCompiler valueCompiler) {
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