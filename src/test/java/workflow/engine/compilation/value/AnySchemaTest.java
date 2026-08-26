package workflow.engine.compilation.value;

import java.util.Map;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.AnySchema;

import static org.junit.jupiter.api.Assertions.*;

class AnySchemaTest {
    @Test
    void createsOpenNullableSchema() {
        AnySchema schema = AnySchema.open(true);

        assertFalse(schema.isRestricted());
        assertTrue(schema.isNullable());
        assertNull(schema.getAllowedValues());
    }

    @Test
    void createsRestrictedNonNullableSchema() {
        AnySchema schema = AnySchema.restricted(Set.of("example text 1", 2, 3.0, true, List.of(1, 2), Map.of("text", "example text", "number", 1)), false);

        assertTrue(schema.isRestricted());
        assertFalse(schema.isNullable());
        assertEquals(Set.of("example text 1", 2, 3.0, true, List.of(1, 2), Map.of("text", "example text", "number", 1)), schema.getAllowedValues());
    }

    @Test
    void restrictedSchemaRequiresAllowedValues() {
        assertThrows(IllegalArgumentException.class, () -> new AnySchema(null, true, false));
    }
}