package workflow.engine.compilation.value;

import java.util.Set;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.StringSchema;

import static org.junit.jupiter.api.Assertions.*;

class StringSchemaTest {
    @Test
    void createsOpenNullableSchema() {
        StringSchema schema = StringSchema.open(true);

        assertFalse(schema.isRestricted());
        assertTrue(schema.isNullable());
        assertNull(schema.getAllowedValues());
    }

    @Test
    void createsRestrictedNonNullableSchema() {
        StringSchema schema = StringSchema.restricted(Set.of("example text 1", "example text 2"), false);

        assertTrue(schema.isRestricted());
        assertFalse(schema.isNullable());
        assertEquals(Set.of("example text 1", "example text 2"), schema.getAllowedValues());
    }

    @Test
    void restrictedSchemaRequiresAllowedValues() {
        assertThrows(IllegalArgumentException.class, () -> new StringSchema(null, true, false));
    }
}