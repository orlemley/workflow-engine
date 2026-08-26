package workflow.engine.compilation.value;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import workflow.engine.compilation.OutputReference;
import workflow.engine.compilation.value.OutputReferenceTemplatePart;
import workflow.engine.compilation.value.StringTemplatePart;
import workflow.engine.compilation.value.TemplatePart;
import workflow.engine.compilation.value.TemplateValue;

class TemplateValueTest {
    @Test
    void acceptsTemplateContainingOutputReference() {
        TemplateValue value = new TemplateValue(List.of(
                new StringTemplatePart("Hello "),
                new OutputReferenceTemplatePart(
                        new OutputReference("source", "name")
                )
        ));

        assertEquals(2, value.getTemplateParts().size());
    }

    @Test
    void rejectsNullTemplatePartsList() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TemplateValue(null)
        );

        assertEquals(
                "Template parts list cannot be null or empty",
                exception.getMessage()
        );
    }

    @Test
    void rejectsEmptyTemplatePartsList() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new TemplateValue(List.of())
        );
    }

    @Test
    void rejectsNullTemplatePart() {
        List<TemplatePart> parts = new ArrayList<>();

        parts.add(new OutputReferenceTemplatePart(
                new OutputReference("source", "name")
        ));
        parts.add(null);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TemplateValue(parts)
        );

        assertEquals(
                "Template part cannot be null",
                exception.getMessage()
        );
    }

    @Test
    void requiresAtLeastOneOutputReference() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new TemplateValue(List.of(
                        new StringTemplatePart("plain text")
                ))
        );

        assertEquals(
                "Template parts list must contain at least one output reference",
                exception.getMessage()
        );
    }

    @Test
    void copiesTemplatePartsList() {
        List<TemplatePart> parts = new ArrayList<>();

        parts.add(new OutputReferenceTemplatePart(
                new OutputReference("source", "name")
        ));

        TemplateValue value = new TemplateValue(parts);

        parts.add(new StringTemplatePart("later"));

        assertEquals(1, value.getTemplateParts().size());
    }

    @Test
    void returnedTemplatePartsAreUnmodifiable() {
        TemplateValue value = new TemplateValue(List.of(
                new OutputReferenceTemplatePart(
                        new OutputReference("source", "name")
                )
        ));

        assertThrows(
                UnsupportedOperationException.class,
                () -> value.getTemplateParts().add(
                        new StringTemplatePart("later")
                )
        );
    }
}