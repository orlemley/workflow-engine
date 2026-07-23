package engine.compilation.value;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ListSchemaTest {
    @Test
    void createsListSchemaWithNullableElementSchema() {
        ListSchema schema = new ListSchema(StringSchema.open(true), true);

        ValueSchema elementSchema = schema.getElementSchema();

        assertInstanceOf(StringSchema.class, elementSchema);
        assertTrue(elementSchema.isNullable());
        assertTrue(schema.isNullable());
    }

    @Test
    void createsListSchemaWithNonNullableElementSchema() {
        ListSchema schema = new ListSchema(IntegerSchema.open(false), false);

        ValueSchema elementSchema = schema.getElementSchema();

        assertInstanceOf(IntegerSchema.class, elementSchema);
        assertFalse(elementSchema.isNullable());
        assertFalse(schema.isNullable());
    }

    @Test
    void doesNotThrowIfNullElementSchema() {
        assertDoesNotThrow(() -> new ListSchema(null, true));
    }
}