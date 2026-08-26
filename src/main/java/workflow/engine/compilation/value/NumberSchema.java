package workflow.engine.compilation.value;

import java.util.Set;

public class NumberSchema implements ValueSchema {
    private final Set<Number> allowedValues;
    private final boolean valuesRestricted;
    private final boolean nullable;

    public NumberSchema(Set<Number> allowedValues, boolean valuesRestricted, boolean nullable) {
        if (allowedValues == null && valuesRestricted) {
            throw new IllegalArgumentException("Allowed values set cannot be null in a restricted number schema");
        }

        this.allowedValues = allowedValues == null ? null : Set.copyOf(allowedValues);
        this.valuesRestricted = valuesRestricted;
        this.nullable = nullable;
    }

    public static NumberSchema restricted(Set<Number> allowedValues, boolean nullable) {
        return new NumberSchema(allowedValues, true, nullable);
    }

    public static NumberSchema open(boolean nullable) {
        return new NumberSchema(null, false, nullable);
    }

    public Set<Number> getAllowedValues() {
        return allowedValues;
    }

    public boolean isRestricted() {
        return valuesRestricted;
    }

    public boolean isNullable() {
        return nullable;
    }
}