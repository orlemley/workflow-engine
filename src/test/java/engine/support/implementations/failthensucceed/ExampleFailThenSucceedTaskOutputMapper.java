package engine.support.implementations.failthensucceed;

import engine.execution.TaskOutputMapper;

import java.util.Map;

public class ExampleFailThenSucceedTaskOutputMapper implements TaskOutputMapper<ExampleFailThenSucceedTaskOutput> {
    @Override
    public Map<String, Object> map(ExampleFailThenSucceedTaskOutput output) {
        return Map.of(
                "exampleOutput", output.getExampleOutput()
        );
    }
}