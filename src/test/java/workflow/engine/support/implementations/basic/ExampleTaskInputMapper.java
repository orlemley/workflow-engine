package workflow.engine.support.implementations.basic;

import java.util.Map;
import workflow.engine.execution.TaskInputMapper;

public class ExampleTaskInputMapper implements TaskInputMapper<ExampleTaskInput> {
    @Override
    public ExampleTaskInput map(Map<String, Object> resolvedInput) {
        Object rawExampleInput = resolvedInput.get("exampleInput");

        if (!(rawExampleInput instanceof String)) {
            throw new IllegalArgumentException("Example input must be a string");
        }

        String exampleInput = (String) rawExampleInput;

        return new ExampleTaskInput(exampleInput);
    }
}