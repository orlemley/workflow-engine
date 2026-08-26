package workflow.engine.compilation.value;

import java.util.Set;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.NumberSchema;

import static org.junit.jupiter.api.Assertions.*;

class NumberSchemaTest {
    @Test
    void createsOpenNullableSchema() {
        NumberSchema schema = NumberSchema.open(true);

        assertFalse(schema.isRestricted());
        assertTrue(schema.isNullable());
        assertNull(schema.getAllowedValues());
    }

    @Test
    void createsRestrictedNonNullableSchema() {
        NumberSchema schema = NumberSchema.restricted(Set.of(1, 2, 3.0), false);

        assertTrue(schema.isRestricted());
        assertFalse(schema.isNullable());
        assertEquals(Set.of(1, 2, 3.0), schema.getAllowedValues());
    }

    @Test
    void restrictedSchemaRequiresAllowedValues() {
        assertThrows(IllegalArgumentException.class, () -> new NumberSchema(null, true, false));
    }
}