package workflow.engine.task.tasks.printmessage;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import workflow.engine.execution.TaskOutputMapper;

public class PrintMessageTaskOutputMapper implements TaskOutputMapper<PrintMessageTaskOutput> {
    public Map<String, Object> map(PrintMessageTaskOutput output) {
        Map<String, Object> outputMap = new LinkedHashMap<>();

        outputMap.put("message", output.getMessage());

        return Collections.unmodifiableMap(new LinkedHashMap<>(outputMap));
    }
}