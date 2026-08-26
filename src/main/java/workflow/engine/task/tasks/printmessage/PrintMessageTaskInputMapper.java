package workflow.engine.task.tasks.printmessage;

import java.util.Map;
import workflow.engine.execution.TaskInputMapper;

public class PrintMessageTaskInputMapper implements TaskInputMapper<PrintMessageTaskInput> {

    @Override
    public PrintMessageTaskInput map(Map<String, Object> resolvedInput) {
        if (resolvedInput == null) {
            throw new IllegalArgumentException("Resolved input cannot be null");
        }

        Object rawMessage = resolvedInput.get("message");

        if (!(rawMessage instanceof String)) {
            throw new IllegalArgumentException("Resolved input 'message' must contain a string");
        }

        String message = (String) rawMessage;

        return new PrintMessageTaskInput(message);
    }
}