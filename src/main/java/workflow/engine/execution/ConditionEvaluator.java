package workflow.engine.execution;

import workflow.engine.task.ConditionOperator;

import java.math.BigDecimal;
import java.util.Objects;

public class ConditionEvaluator {
    public boolean evaluate(Object left, ConditionOperator operator, Object right) {
        switch (operator) {
            case EQUALS:
                if (left instanceof Number && right instanceof Number) {
                    return compareNumbers(left, right) == 0;
                } else {
                    return (Objects.equals(left, right));
                }
            case NOT_EQUALS:
                if (left instanceof Number && right instanceof Number) {
                    return compareNumbers(left, right) != 0;
                } else {
                    return !(Objects.equals(left, right));
                }
            case GREATER_THAN:
                return compareNumbers(left, right) > 0;
            case GREATER_THAN_OR_EQUAL:
                return compareNumbers(left, right) >= 0;
            case LESS_THAN:
                return compareNumbers(left, right) < 0;
            case LESS_THAN_OR_EQUAL:
                return compareNumbers(left, right) <= 0;
            default:
                throw new IllegalStateException("Unrecognized operator type: " + operator);
        }
    }

    private int compareNumbers(Object left, Object right) {
        if (!(left instanceof Number)) {
            throw new IllegalStateException("Cannot use greater than/less than operator because left operand is not a Number");
        }

        if (!(right instanceof Number)) {
            throw new IllegalStateException("Cannot use greater than/less than operator because right operand is not a Number");
        }

        BigDecimal leftBigDecimal = (BigDecimal) left;
        BigDecimal rightBigDecimal = (BigDecimal) right;

        return leftBigDecimal.compareTo(rightBigDecimal);
    }
}