package engine.compilation.value;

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

        if (unknownValuesSchema == null && allowUnknownValues) {
            throw new IllegalArgumentException("Unknown values schema cannot be null when unknown values are allowed");
        }

        this.schemaMap = schemaMap;
        this.unknownValuesSchema = unknownValuesSchema;
        this.allowUnknownValues = allowUnknownValues;
        this.nullable = nullable;
    }

    public static ObjectSchema strict(Map<String, ValueSchema> schemaMap, boolean nullable) {
        return new ObjectSchema(schemaMap, null, false, nullable);
    }

    public static ObjectSchema open(Map<String, ValueSchema> schemaMap, ValueSchema unknownValuesSchema, boolean allowUnknownValues, boolean nullable) {
        return new ObjectSchema(schemaMap, unknownValuesSchema, allowUnknownValues, nullable);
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