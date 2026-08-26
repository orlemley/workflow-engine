package workflow.engine.compilation.value;

import workflow.engine.compilation.OutputReference;

public class OutputReferenceTemplatePart implements TemplatePart {
    private final OutputReference outputReference;

    public OutputReferenceTemplatePart(OutputReference outputReference) {
        if (outputReference == null) {
            throw new IllegalArgumentException("Output reference cannot be null");
        }

        this.outputReference = outputReference;
    }

    public OutputReference getOutputReference() {
        return outputReference;
    }
}