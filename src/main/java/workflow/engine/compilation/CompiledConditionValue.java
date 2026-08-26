package workflow.engine.compilation;

import workflow.engine.compilation.value.CompiledValue;
import workflow.engine.compilation.value.ValueSchema;

public class CompiledConditionValue {
    private final CompiledValue compiledValue;
    private final ValueSchema valueSchema;

    public CompiledConditionValue(CompiledValue compiledValue, ValueSchema valueSchema) {
        if (compiledValue == null) {
            throw new IllegalArgumentException("Compiled value cannot be null");
        }

        if (valueSchema == null) {
            throw new IllegalArgumentException("Value schema cannot be null");
        }

        this.compiledValue = compiledValue;
        this.valueSchema = valueSchema;
    }

    public CompiledValue getCompiledValue() {
        return compiledValue;
    }

    public ValueSchema getValueSchema() {
        return valueSchema;
    }
}