package workflow.engine.support.implementations.basic;

import workflow.engine.execution.TaskOutputMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

public class ExampleTaskOutputMapper implements TaskOutputMapper<ExampleTaskOutput> {
    @Override
    public Map<String, Object> map(ExampleTaskOutput output) {
        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("exampleOutput", output.getExampleOutput());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}