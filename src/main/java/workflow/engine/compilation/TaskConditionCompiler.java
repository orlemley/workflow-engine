package workflow.engine.compilation;

import workflow.engine.compilation.value.*;
import workflow.engine.task.ConditionOperator;
import workflow.engine.task.TaskCondition;
import workflow.engine.task.TaskType;

import java.util.Optional;

public class TaskConditionCompiler {
    private final ValueCompiler valueCompiler;

    public TaskConditionCompiler(ValueCompiler valueCompiler) {
        if (valueCompiler == null) {
            throw new IllegalArgumentException("Value compiler cannot be null");
        }

        this.valueCompiler = valueCompiler;
    }

    public CompiledTaskCondition compile(TaskCondition taskCondition, TaskCompilationContext context) {
        if (taskCondition == null) {
            throw new IllegalArgumentException("Task condition cannot be null");
        }

        if (context == null) {
            throw new IllegalArgumentException("Task compilation context cannot be null");
        }

        CompiledConditionValue leftCompiledConditionValue = compileConditionValue("condition.left", taskCondition.getLeftValue(), context);
        CompiledConditionValue rightCompiledConditionValue = compileConditionValue("condition.right", taskCondition.getRightValue(), context);

        ConditionOperator conditionOperator = taskCondition.getConditionOperator();

        validateConditionSchemas(conditionOperator, leftCompiledConditionValue.getValueSchema(), rightCompiledConditionValue.getValueSchema());

        return new CompiledTaskCondition(leftCompiledConditionValue.getCompiledValue(), taskCondition.getConditionOperator(), rightCompiledConditionValue.getCompiledValue());
    }

    private CompiledConditionValue compileConditionValue(String path, Object rawValue, TaskCompilationContext context) {
        if (rawValue instanceof Boolean) {
            CompiledValue compiledValue = valueCompiler.compile(path, rawValue, new BooleanSchema(false), context);

            return new CompiledConditionValue(compiledValue, new BooleanSchema(false));
        } else if (rawValue instanceof Integer) {
            CompiledValue compiledValue = valueCompiler.compile(path, rawValue, IntegerSchema.open(false), context);

            return new CompiledConditionValue(compiledValue, IntegerSchema.open(false));
        } else if (rawValue instanceof Number) {
            CompiledValue compiledValue = valueCompiler.compile(path, rawValue, NumberSchema.open(false), context);

            return new CompiledConditionValue(compiledValue, NumberSchema.open(false));
        } else if (rawValue instanceof String) {
            Optional<OutputReference> optionalRawOutputReference = valueCompiler.parseOutputReference((String) rawValue);

            if (optionalRawOutputReference.isPresent()) {
                OutputReference rawOutputReference = optionalRawOutputReference.get();

                TaskType referencedTaskType = context.getTaskDefinition(rawOutputReference.getTaskId()).getType();

                ValueSchema referencedTaskOutputSchema = context.getTaskRegistry().getRegistration(referencedTaskType).getOutputSchema().getSchemaMap().get(rawOutputReference.getOutputName());

                CompiledValue compiledValue = valueCompiler.compile(path, rawValue, referencedTaskOutputSchema, context);

                return new CompiledConditionValue(compiledValue, referencedTaskOutputSchema);
            } else {
                CompiledValue compiledValue = valueCompiler.compile(path, rawValue, StringSchema.open(false), context);

                return new CompiledConditionValue(compiledValue, StringSchema.open(false));
            }
        } else {
            throw new WorkflowCompilationException("Unrecognized condition value type at '" + path + "'");
        }
    }

    private void validateConditionSchemas(ConditionOperator conditionOperator, ValueSchema leftValueSchema, ValueSchema rightValueSchema) {
        switch (conditionOperator) {
            case EQUALS, NOT_EQUALS:
                if (leftValueSchema instanceof AnySchema || rightValueSchema instanceof AnySchema) {
                    return;
                } else if (leftValueSchema instanceof BooleanSchema && rightValueSchema instanceof BooleanSchema) {
                    return;
                } else if (leftValueSchema instanceof StringSchema && rightValueSchema instanceof StringSchema) {
                    return;
                } else if (
                        (leftValueSchema instanceof NumberSchema || leftValueSchema instanceof  IntegerSchema)
                        && (rightValueSchema instanceof NumberSchema || rightValueSchema instanceof  IntegerSchema)
                ) {
                    return;
                } else {
                    throw new WorkflowCompilationException("Equality comparison requires compatible operand types, " + "but operands are " + describeSchema(leftValueSchema) + " and " + describeSchema(rightValueSchema));
                }
            case GREATER_THAN, GREATER_THAN_OR_EQUAL, LESS_THAN, LESS_THAN_OR_EQUAL:
                if (leftValueSchema instanceof AnySchema || rightValueSchema instanceof AnySchema) {
                    return;
                } else if (
                        (leftValueSchema instanceof NumberSchema || leftValueSchema instanceof  IntegerSchema)
                        && (rightValueSchema instanceof NumberSchema || rightValueSchema instanceof  IntegerSchema)
                    ) {
                    return;
                } else {
                    throw new WorkflowCompilationException("Greater than/less than comparison requires numeric operands, " + "but operands are " + describeSchema(leftValueSchema) + " and " + describeSchema(rightValueSchema));
                }
        }
    }

    private String describeSchema(ValueSchema schema) {
        if (schema instanceof BooleanSchema) {
            return "boolean";
        } else if (schema instanceof IntegerSchema) {
            return "integer";
        } else if (schema instanceof NumberSchema) {
            return "number";
        } else if (schema instanceof StringSchema) {
            return "string";
        } else if (schema instanceof AnySchema) {
            return "any";
        } else if (schema instanceof ListSchema) {
            return "list";
        } else if (schema instanceof ObjectSchema) {
            return "object";
        } else {
            return schema.getClass().getSimpleName();
        }
    }
}