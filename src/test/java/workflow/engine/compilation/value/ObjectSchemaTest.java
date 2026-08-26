package workflow.engine.compilation.value;

import java.util.Map;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.NumberSchema;
import workflow.engine.compilation.value.ObjectSchema;
import workflow.engine.compilation.value.StringSchema;
import workflow.engine.compilation.value.ValueSchema;

import static org.junit.jupiter.api.Assertions.*;

class ObjectSchemaTest {
    @Test
    void createsOpenNullableSchemaWithNullUnknownValuesSchema() {
        Map<String, ValueSchema> subSchema = Map.of(
                "text", StringSchema.open(false),
                "number", NumberSchema.open(false)
        );

        ObjectSchema schema = ObjectSchema.open(subSchema, null, true);

        assertTrue(schema.allowsUnknownValues());
        assertTrue(schema.isNullable());
        assertNull(schema.getUnknownValuesSchema());
    }

    @Test
    void createsOpenNullableSchemaWithStringUnknownValuesSchema() {
        Map<String, ValueSchema> subSchema = Map.of(
                "text", StringSchema.open(false),
                "number", NumberSchema.open(false)
        );

        ObjectSchema schema = ObjectSchema.open(subSchema, StringSchema.open(true), true);

        assertTrue(schema.allowsUnknownValues());
        assertTrue(schema.isNullable());
        assertInstanceOf(StringSchema.class, schema.getUnknownValuesSchema());
    }

    @Test
    void createsRestrictedNonNullableSchema() {
        Map<String, ValueSchema> subSchema = Map.of(
                "text", StringSchema.open(false),
                "number", NumberSchema.open(false)
        );

        ObjectSchema schema = ObjectSchema.restricted(subSchema, false);

        assertFalse(schema.allowsUnknownValues());
        assertFalse(schema.isNullable());
        assertEquals(subSchema, schema.getSchemaMap());
    }
}