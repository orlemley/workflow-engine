package workflow.engine.compilation.value;

import java.util.List;

public class TemplateValue implements CompiledValue {
    private final List<TemplatePart> templateParts;

    public TemplateValue(List<TemplatePart> templateParts) {
        if (templateParts == null || templateParts.isEmpty()) {
            throw new IllegalArgumentException("Template parts list cannot be null or empty");
        }

        boolean hasOutputReference = false;

        for (TemplatePart part : templateParts) {
            if (part == null) {
                throw new IllegalArgumentException("Template part cannot be null");
            }

            if (part instanceof OutputReferenceTemplatePart) {
                hasOutputReference = true;
            }
        }

        if (!hasOutputReference) {
            throw new IllegalArgumentException("Template parts list must contain at least one output reference");
        }

        this.templateParts = List.copyOf(templateParts);
    }

    public List<TemplatePart> getTemplateParts() {
        return templateParts;
    }
}