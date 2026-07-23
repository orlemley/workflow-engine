package engine.support.implementations.basic;

import engine.execution.TaskOutputMapper;

import java.util.Map;

public class ExampleTaskOutputMapper implements TaskOutputMapper<ExampleTaskOutput> {
    @Override
    public Map<String, Object> map(ExampleTaskOutput output) {
        return Map.of(
                "exampleOutput", output.getExampleOutput()
        );
    }
}