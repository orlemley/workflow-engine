package workflow.engine.support.implementations.failthensucceed;

import java.util.Map;
import workflow.engine.execution.TaskInputMapper;

public class ExampleFailThenSucceedTaskInputMapper implements TaskInputMapper<ExampleFailThenSucceedTaskInput> {
    @Override
    public ExampleFailThenSucceedTaskInput map(Map<String, Object> resolvedInput) {
        Object rawExampleInput = resolvedInput.get("exampleInput");

        if (!(rawExampleInput instanceof String)) {
            throw new IllegalArgumentException("Example input must be a string");
        }

        String exampleInput = (String) rawExampleInput;

        Object rawFailuresBeforeSuccess = resolvedInput.get("failuresBeforeSuccess");

        if (!(rawFailuresBeforeSuccess instanceof Integer)) {
            throw new IllegalArgumentException("Failures before success must be integer");
        }

        Integer failuresBeforeSuccess = (Integer) rawFailuresBeforeSuccess;

        return new ExampleFailThenSucceedTaskInput(exampleInput, failuresBeforeSuccess);
    }
}