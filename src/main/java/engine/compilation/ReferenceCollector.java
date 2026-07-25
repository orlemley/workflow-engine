package engine.compilation;

import java.util.LinkedHashSet;
import java.util.Set;
import engine.compilation.value.*;

public class ReferenceCollector {

    public Set<OutputReference> collect(CompiledTaskInput input) {
        if (input == null) {
            throw new IllegalArgumentException("Compiled task input cannot be null");
        }

        ObjectValue inputRoot = input.getInputRoot();

        if (inputRoot == null) {
            throw new IllegalArgumentException("Input root cannot be null");
        }

        Set<OutputReference> outputReferences = new LinkedHashSet<>();

        collectInto(inputRoot, outputReferences);

        return Set.copyOf(outputReferences);

    }

    private void collectInto(CompiledValue value, Set<OutputReference> outputReferences) {
        if (value instanceof LiteralValue) {
            return;
        }

        if (value instanceof OutputReferenceValue referenceValue) {
            outputReferences.add(referenceValue.getOutputReference());

            return;
        }

        if (value instanceof TemplateValue) {
            for (TemplatePart templatePart : ((TemplateValue) value).getTemplateParts()) {
                if (templatePart instanceof OutputReferenceTemplatePart) {
                    outputReferences.add(((OutputReferenceTemplatePart) templatePart).getOutputReference());
                }
            }

            return;
        }

        if (value instanceof ObjectValue objectValue) {
            for (CompiledValue nestedValue : objectValue.getFields().values()) {
                collectInto(nestedValue, outputReferences);
            }

            return;
        }

        if (value instanceof ListValue listValue) {
            for (CompiledValue nestedValue : listValue.getValues()) {
                collectInto(nestedValue, outputReferences);
            }

            return;
        }

        throw new IllegalStateException("Unsupported compiled value type: " + value.getClass().getName());
    }
}