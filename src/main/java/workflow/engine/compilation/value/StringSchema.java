package workflow.engine.compilation.value;

import java.util.Set;

public class StringSchema implements ValueSchema {
    private final Set<String> allowedValues;
    private final boolean valuesRestricted;
    private final boolean nullable;

    public StringSchema(Set<String> allowedValues, boolean valuesRestricted, boolean nullable) {
        if (allowedValues == null && valuesRestricted) {
            throw new IllegalArgumentException("Allowed values set cannot be null in a restricted string schema");
        }

        this.allowedValues = allowedValues == null ? null : Set.copyOf(allowedValues);
        this.valuesRestricted = valuesRestricted;
        this.nullable = nullable;
    }

    public static StringSchema restricted(Set<String> allowedValues, boolean nullable) {
        return new StringSchema(allowedValues, true, nullable);
    }

    public static StringSchema open(boolean nullable) {
        return new StringSchema(null, false, nullable);
    }

    public Set<String> getAllowedValues() {
        return allowedValues;
    }

    public boolean isRestricted() {
        return valuesRestricted;
    }

    public boolean isNullable() {
        return nullable;
    }
}