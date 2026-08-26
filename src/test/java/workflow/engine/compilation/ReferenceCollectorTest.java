package workflow.engine.compilation;

import java.util.Map;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import workflow.engine.compilation.CompiledTaskInput;
import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.ReferenceCollector;
import workflow.engine.compilation.value.ListValue;
import workflow.engine.compilation.value.LiteralValue;
import workflow.engine.compilation.value.ObjectValue;
import workflow.engine.compilation.value.OutputReferenceTemplatePart;
import workflow.engine.compilation.value.OutputReferenceValue;
import workflow.engine.compilation.value.StringTemplatePart;
import workflow.engine.compilation.value.TemplateValue;

class ReferenceCollectorTest {
    private final ReferenceCollector collector = new ReferenceCollector();

    @Test
    void throwsIfNullInput() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> collector.collect((CompiledTaskInput) null));

        assertEquals("Compiled task input cannot be null", exception.getMessage());
    }

    @Test
    void returnsEmptySetForLiteralOnlyInput() {
        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "text", new LiteralValue("example text"),
                                "number", new LiteralValue(3)
                        )
                )
        );

        Set<OutputReference> references = collector.collect(input);

        assertTrue(references.isEmpty());
    }

    @Test
    void collectsDirectOutputReference() {
        OutputReference reference = new OutputReference("producer", "content");

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "content", new OutputReferenceValue(reference)
                        )
                )
        );

        Set<OutputReference> references = collector.collect(input);

        assertEquals(Set.of(reference), references);
    }

    @Test
    void collectsReferencesNestedInsideObjectsAndLists() {
        OutputReference firstReference = new OutputReference("task-1", "output-1");

        OutputReference secondReference = new OutputReference("task-2", "output-2");

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "object", new ObjectValue(
                                        Map.of(
                                                "list", new ListValue(
                                                        List.of(
                                                            new LiteralValue("example text"),
                                                            new OutputReferenceValue(firstReference),
                                                            new OutputReferenceValue(secondReference)
                                                        )
                                                )
                                        )
                                )
                        )
                )
        );

        Set<OutputReference> references = collector.collect(input);

        assertEquals(Set.of(firstReference, secondReference), references);
    }

    @Test
    void deduplicatesEquivalentReferences() {
        OutputReference firstReference = new OutputReference("task-1", "example text");

        OutputReference secondReference = new OutputReference("task-1", "example text");

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "first", new OutputReferenceValue(firstReference),
                                "second", new OutputReferenceValue(secondReference)
                        )
                )
        );

        Set<OutputReference> references = collector.collect(input);

        assertEquals(1, references.size());
        assertTrue(references.contains(firstReference));
    }

    @Test
    void collectsTemplateReference() {
        OutputReference reference = new OutputReference("task-1", " text");

        CompiledTaskInput input = new CompiledTaskInput(
                new ObjectValue(
                        Map.of(
                                "message", new TemplateValue(
                                        List.of(
                                                new StringTemplatePart("example"),
                                                new OutputReferenceTemplatePart(reference)
                                        )
                                )
                        )
                )
        );

        Set<OutputReference> references = collector.collect(input);

        assertEquals(Set.of(reference), references);
    }
}