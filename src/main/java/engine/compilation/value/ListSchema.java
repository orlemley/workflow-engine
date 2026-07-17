package engine.compilation.value;

public class ListSchema implements ValueSchema {
    private final ValueSchema elementSchema;
    private final boolean nullable;

    public ListSchema(ValueSchema elementSchema, boolean nullable) {
        if (elementSchema == null) {
            throw new IllegalArgumentException("Element schema cannot be null");
        }
        this.elementSchema = elementSchema;
        this.nullable = nullable;
    }

    public boolean isNullable() {
        return nullable;
    }

    public ValueSchema getElementSchema() {
        return elementSchema;
    }
}