package workflow.engine.compilation.value;

public class BooleanSchema implements ValueSchema {
    private final boolean nullable;

    public BooleanSchema(boolean nullable) {
        this.nullable = nullable;
    }

    public boolean isNullable() {
        return nullable;
    }
}