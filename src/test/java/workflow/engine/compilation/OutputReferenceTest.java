package workflow.engine.compilation;

import java.util.Map;
import org.junit.jupiter.api.Test;
import workflow.engine.compilation.OutputReference;

import static org.junit.jupiter.api.Assertions.*;

class OutputReferenceTest {
    @Test
    void storesValuesAndUsesStringMethod() {
        OutputReference reference = new OutputReference("task-1", "text");

        assertEquals("task-1", reference.getTaskId());
        assertEquals("text", reference.getOutputName());
        assertEquals("task-1.text", reference.toString());
    }

    @Test
    void usesEqualsMethodAndHashCodeMethod() {
        OutputReference reference1 = new OutputReference("task-1", "text");
        OutputReference reference2 = new OutputReference("task-1", "text");

        Map<String, OutputReference> referenceMap = Map.of("reference2", reference2);

        assertEquals(reference1, reference2);
        assertTrue(referenceMap.containsValue(reference1));
        assertEquals(reference1.hashCode(), reference2.hashCode());
        assertNotEquals(new OutputReference("task-2", "text"), reference1);
        assertNotEquals(new OutputReference("producer", "other"), reference1);
        assertNotEquals(null, reference1);
        assertNotEquals("task-1.text", reference1);
    }

    @Test
    void throwsIfInvalidArgument() {
        assertThrows(IllegalArgumentException.class, () -> new OutputReference(null, "text"));
        assertThrows(IllegalArgumentException.class, () -> new OutputReference("   ", "text"));
        assertThrows(IllegalArgumentException.class, () -> new OutputReference("task-1", null));
        assertThrows(IllegalArgumentException.class, () -> new OutputReference("task-1", "   "));
    }
}