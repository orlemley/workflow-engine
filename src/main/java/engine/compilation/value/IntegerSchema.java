package engine.compilation.value;

import java.util.Map;
import java.util.Set;

public class IntegerSchema implements ValueSchema {
    private final Set<Integer> allowedValues;
    private final boolean valuesRestricted;
    private final boolean nullable;

    public IntegerSchema(Set<Integer> allowedValues, boolean valuesRestricted, boolean nullable) {
        if (allowedValues == null && valuesRestricted) {
            throw new IllegalArgumentException("Allowed values set cannot be null in a restricted integer schema");
        }

        this.allowedValues = allowedValues == null ? null : Set.copyOf(allowedValues);
        this.valuesRestricted = valuesRestricted;
        this.nullable = nullable;
    }

    public static IntegerSchema restricted(Set<Integer> allowedValues, boolean nullable) {
        return new IntegerSchema(allowedValues, true, nullable);
    }

    public static IntegerSchema open(boolean nullable) {
        return new IntegerSchema(null, false, nullable);
    }

    public Set<Integer> getAllowedValues() {
        return allowedValues;
    }

    public boolean isRestricted() {
        return valuesRestricted;
    }

    public boolean isNullable() {
        return nullable;
    }
}