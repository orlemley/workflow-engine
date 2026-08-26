package workflow.engine.compilation.value;

import workflow.engine.compilation.OutputReference;

public class OutputReferenceValue implements CompiledValue {
    private final OutputReference outputReference;

    public OutputReferenceValue(OutputReference outputReference) {
        if (outputReference == null) {
            throw new IllegalArgumentException("Output reference cannot be null");
        }

        this.outputReference = outputReference;
    }

    public OutputReference getOutputReference() {
        return outputReference;
    }
}