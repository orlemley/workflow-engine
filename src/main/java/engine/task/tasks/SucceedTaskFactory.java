package engine.task.tasks;

import engine.task.ConfigErrors;
import engine.task.TaskFactory;
import engine.task.WorkflowTask;
import engine.workflow.TaskDefinition;

import java.util.Map;

public class SucceedTaskFactory implements TaskFactory {
    @Override
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();

        Object rawOutput = config.get("output");

        if (!(rawOutput instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(definition.getId(), "string", "output"));
        }

        String output = (String) rawOutput;

        String message = "Successfully ran with output " + output;

        return new SucceedTask(output, message);
    }
}