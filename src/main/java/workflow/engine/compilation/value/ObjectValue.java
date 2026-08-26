package workflow.engine.compilation.value;

import java.util.Map;

public class ObjectValue implements CompiledValue {
    private final Map<String, CompiledValue> fields;

    public ObjectValue(Map<String, CompiledValue> fields) {
        if (fields == null) {
            throw new IllegalArgumentException("Fields cannot be null");
        }

        for (Map.Entry<String, CompiledValue> entry : fields.entrySet()) {
            String key = entry.getKey();

            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Object field names cannot be null or blank");
            }

            if (entry.getValue() == null) {
                throw new IllegalArgumentException("Object field cannot be null: " + key) ;
            }
        }

        this.fields = Map.copyOf(fields);
    }

    public Map<String, CompiledValue> getFields() {
        return fields;
    }
}