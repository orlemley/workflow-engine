package workflow.engine.compilation.value;

import java.util.Set;

public class AnySchema implements ValueSchema {
    private final Set<Object> allowedValues;
    private final boolean valuesRestricted;
    private final boolean nullable;

    public AnySchema(Set<Object> allowedValues, boolean valuesRestricted, boolean nullable) {
        if (allowedValues == null && valuesRestricted) {
            throw new IllegalArgumentException("Allowed values set cannot be null in a restricted any schema");
        }

        this.allowedValues = allowedValues == null ? null : Set.copyOf(allowedValues);
        this.valuesRestricted = valuesRestricted;
        this.nullable = nullable;
    }

    public static AnySchema restricted(Set<Object> allowedValues, boolean nullable) {
        return new AnySchema(allowedValues, true, nullable);
    }

    public static AnySchema open(boolean nullable) {
        return new AnySchema(null, false, nullable);
    }

    public Set<Object> getAllowedValues() {
        return allowedValues;
    }

    public boolean isRestricted() {
        return valuesRestricted;
    }

    public boolean isNullable() {
        return nullable;
    }
}