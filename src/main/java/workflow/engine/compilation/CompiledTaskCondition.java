package workflow.engine.compilation;

import workflow.engine.compilation.value.CompiledValue;
import workflow.engine.task.ConditionOperator;

public class CompiledTaskCondition {
    private final CompiledValue leftCompiledValue;
    private final ConditionOperator conditionOperator;
    private final CompiledValue rightCompiledValue;

    public CompiledTaskCondition(CompiledValue leftCompiledValue, ConditionOperator conditionOperator, CompiledValue rightCompiledValue) {
        if (leftCompiledValue == null) {
            throw new IllegalArgumentException("Left compiled value cannot be null");
        }

        if (conditionOperator == null) {
            throw new IllegalArgumentException("Condition operator cannot be null");
        }

        if (rightCompiledValue == null) {
            throw new IllegalArgumentException("Right compiled value cannot be null");
        }

        this.leftCompiledValue = leftCompiledValue;
        this.conditionOperator = conditionOperator;
        this.rightCompiledValue = rightCompiledValue;
    }

    public CompiledValue getLeftCompiledValue() {
        return leftCompiledValue;
    }

    public ConditionOperator getConditionOperator() {
        return conditionOperator;
    }

    public CompiledValue getRightCompiledValue() {
        return rightCompiledValue;
    }
}