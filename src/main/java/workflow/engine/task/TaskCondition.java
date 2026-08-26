package workflow.engine.task;

public class TaskCondition {
    private final Object leftValue;
    private final ConditionOperator conditionOperator;
    private final Object rightValue;

    public TaskCondition(Object leftValue, ConditionOperator conditionOperator, Object rightValue) {
        if (leftValue == null) {
            throw new IllegalArgumentException("Left value cannot be null");
        }

        if (conditionOperator == null) {
            throw new IllegalArgumentException("Condition operator cannot be null");
        }

        if (rightValue == null) {
            throw new IllegalArgumentException("Right value cannot be null");
        }

        this.leftValue = leftValue;
        this.conditionOperator = conditionOperator;
        this.rightValue = rightValue;
    }

    public Object getLeftValue() {
        return leftValue;
    }

    public ConditionOperator getConditionOperator() {
        return conditionOperator;
    }

    public Object getRightValue() {
        return rightValue;
    }
}