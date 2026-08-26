package workflow.engine.compilation.value;

import java.util.Set;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.IntegerSchema;

import static org.junit.jupiter.api.Assertions.*;

class IntegerSchemaTest {
    @Test
    void createsOpenNullableSchema() {
        IntegerSchema schema = IntegerSchema.open(true);

        assertFalse(schema.isRestricted());
        assertTrue(schema.isNullable());
        assertNull(schema.getAllowedValues());
    }

    @Test
    void createsRestrictedNonNullableSchema() {
        IntegerSchema schema = IntegerSchema.restricted(Set.of(1, 2), false);

        assertTrue(schema.isRestricted());
        assertFalse(schema.isNullable());
        assertEquals(Set.of(1, 2), schema.getAllowedValues());
    }

    @Test
    void restrictedSchemaRequiresAllowedValues() {
        assertThrows(IllegalArgumentException.class, () -> new IntegerSchema(null, true, false));
    }
}