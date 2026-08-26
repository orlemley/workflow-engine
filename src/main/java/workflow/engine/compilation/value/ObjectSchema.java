package workflow.engine.compilation.value;

import java.util.Map;

public class ObjectSchema implements ValueSchema {
    private final Map<String, ValueSchema> schemaMap;
    private final ValueSchema unknownValuesSchema;
    private final boolean allowUnknownValues;
    private final boolean nullable;

    public ObjectSchema(Map<String, ValueSchema> schemaMap, ValueSchema unknownValuesSchema, boolean allowUnknownValues, boolean nullable) {
        if (schemaMap == null) {
            throw new IllegalArgumentException("Object schema map cannot be null");
        }

        this.schemaMap = Map.copyOf(schemaMap);
        this.unknownValuesSchema = unknownValuesSchema;
        this.allowUnknownValues = allowUnknownValues;
        this.nullable = nullable;
    }

    public static ObjectSchema restricted(Map<String, ValueSchema> schemaMap, boolean nullable) {
        return new ObjectSchema(schemaMap, null, false, nullable);
    }

    public static ObjectSchema open(Map<String, ValueSchema> schemaMap, ValueSchema unknownValuesSchema, boolean nullable) {
        return new ObjectSchema(schemaMap, unknownValuesSchema, true, nullable);
    }

    public Map<String, ValueSchema> getSchemaMap() {
        return schemaMap;
    }

    public ValueSchema getUnknownValuesSchema() {
        return unknownValuesSchema;
    }

    public boolean allowsUnknownValues() {
        return allowUnknownValues;
    }

    public boolean isNullable() {
        return nullable;
    }
}