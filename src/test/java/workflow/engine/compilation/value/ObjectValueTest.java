package workflow.engine.compilation.value;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.value.CompiledValue;
import workflow.engine.compilation.value.LiteralValue;
import workflow.engine.compilation.value.ObjectValue;

import static org.junit.jupiter.api.Assertions.*;

class ObjectValueTest {
    @Test
    void storesFields() {
        LiteralValue text = new LiteralValue("example text");
        LiteralValue number = new LiteralValue(3);

        ObjectValue value = new ObjectValue(Map.of("text", text, "number", number));

        assertSame(text, value.getFields().get("text"));
        assertSame(number, value.getFields().get("number"));
    }

    @Test
    void throwsIfNullFieldsMap() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new ObjectValue(null));

        assertEquals("Fields cannot be null", exception.getMessage());
    }

    @Test
    void throwsIfNullFieldName() {
        Map<String, CompiledValue> fields = new LinkedHashMap<>();

        fields.put(null, new LiteralValue("example text"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new ObjectValue(fields));

        assertEquals("Object field names cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfBlankFieldName() {
        Map<String, CompiledValue> fields = new LinkedHashMap<>();

        fields.put("   ", new LiteralValue("example text"));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new ObjectValue(fields));

        assertEquals("Object field names cannot be null or blank", exception.getMessage());
    }

    @Test
    void throwsIfNullFieldValue() {
        Map<String, CompiledValue> fields = new LinkedHashMap<>();

        fields.put("text", null);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> new ObjectValue(fields));

        assertEquals("Object field cannot be null: text", exception.getMessage());
    }

    @Test
    void copiesInputMap() {
        Map<String, CompiledValue> fields = new LinkedHashMap<>();

        fields.put("text", new LiteralValue("example text"));

        ObjectValue value = new ObjectValue(fields);

        fields.put("number", new LiteralValue(3));

        assertFalse(value.getFields().containsKey("number"));
    }

    @Test
    void returnedFieldsMapIsUnmodifiable() {
        ObjectValue value = new ObjectValue(Map.of("text", new LiteralValue("example text")));

        assertThrows(UnsupportedOperationException.class, () -> value.getFields().put("number", new LiteralValue(3)));
    }
}