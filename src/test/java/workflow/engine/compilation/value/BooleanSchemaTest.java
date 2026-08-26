package workflow.engine.compilation.value;

import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.BooleanSchema;

import static org.junit.jupiter.api.Assertions.*;

class BooleanSchemaTest {
    @Test
    void createsNullableSchema() {
        BooleanSchema schema = new BooleanSchema(true);

        assertTrue(schema.isNullable());
    }

    @Test
    void createsNonNullableSchema() {
        BooleanSchema schema = new BooleanSchema(false);

        assertFalse(schema.isNullable());
    }
}