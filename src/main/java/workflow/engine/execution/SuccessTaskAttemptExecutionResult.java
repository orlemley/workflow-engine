package workflow.engine.execution;

import java.util.Map;

public class SuccessTaskAttemptExecutionResult implements TaskAttemptExecutionResult{
    private final Map<String, Object> output;

    public SuccessTaskAttemptExecutionResult(Map<String, Object> output) {
        if (output == null) {
            throw new IllegalArgumentException("Output cannot be null");
        }

        this.output = output;
    }

    public Map<String, Object> getOutput() {
        return output;
    }
}