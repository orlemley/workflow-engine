package workflow.engine.compilation.value;

import java.util.List;

public class ListValue implements CompiledValue {
    private final List<CompiledValue> values;

    public ListValue(List<CompiledValue> values) {
        if (values == null) {
            throw new IllegalArgumentException("Values cannot be null");
        }

        this.values = List.copyOf(values);
    }

    public List<CompiledValue> getValues() {
        return values;
    }
}