package workflow.engine.support.implementations.failthensucceed;

import workflow.engine.execution.TaskOutputMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

public class ExampleFailThenSucceedTaskOutputMapper implements TaskOutputMapper<ExampleFailThenSucceedTaskOutput> {
    @Override
    public Map<String, Object> map(ExampleFailThenSucceedTaskOutput output) {
        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("exampleOutput", output.getExampleOutput());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}