package engine.task.tasks.printmessage;

import java.util.Map;
import engine.execution.TaskOutputMapper;

public class PrintMessageTaskOutputMapper implements TaskOutputMapper<PrintMessageTaskOutput> {
    public Map<String, Object> map(PrintMessageTaskOutput output) {
        return Map.of(
                "message", output.getMessage()
        );
    }
}