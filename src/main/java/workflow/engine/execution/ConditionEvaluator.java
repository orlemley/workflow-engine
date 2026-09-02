package workflow.engine.execution;

import workflow.engine.task.ConditionOperator;

import java.math.BigDecimal;
import java.math.BigInteger;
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

        BigDecimal leftBigDecimal = toBigDecimal(left);
        BigDecimal rightBigDecimal = toBigDecimal(right);

        return leftBigDecimal.compareTo(rightBigDecimal);
    }

    private BigDecimal toBigDecimal(Object value) {
        if (!(value instanceof Number)) {
            throw new IllegalStateException("Cannot compare value because it is not a Number");
        }

        Number number = (Number) value;

        if (number instanceof BigDecimal) {
            return (BigDecimal) number;
        } else if (number instanceof BigInteger) {
            return new BigDecimal((BigInteger) number);
        } else if (
                number instanceof Byte
                        || number instanceof Short
                        || number instanceof Integer
                        || number instanceof Long
        ) {
            return BigDecimal.valueOf(number.longValue());
        } else if (number instanceof Float || number instanceof Double) {
            double doubleValue = number.doubleValue();

            if (!(Double.isFinite(doubleValue))) {
                throw new IllegalStateException("Cannot compare a non-finite number");
            }

            return BigDecimal.valueOf(doubleValue);
        } else {
            try {
                return new BigDecimal(number.toString());
            } catch (NumberFormatException exception) {
                throw new IllegalStateException("Cannot convert number to BigDecimal: " + number, exception);
            }
        }
    }
}