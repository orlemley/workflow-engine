package workflow.engine.compilation.value;

public class LiteralValue implements CompiledValue {
    private final Object value;

    public LiteralValue(Object value) {
        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}