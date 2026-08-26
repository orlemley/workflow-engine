package workflow.engine.support.implementations.failthensucceed;

import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.TaskCompilationContext;
import workflow.engine.compilation.TaskInputCompiler;
import workflow.engine.compilation.ValueCompiler;
import workflow.engine.workflow.TaskDefinition;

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