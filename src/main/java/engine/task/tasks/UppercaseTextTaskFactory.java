package engine.task.tasks;

import java.util.Map;

import engine.task.ConfigErrors;
import engine.workflow.TaskDefinition;
import engine.task.WorkflowTask;
import engine.task.TaskFactory;

public class UppercaseTextTaskFactory implements TaskFactory {
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();

        Object rawText = config.get("text");

        if (!(rawText instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(definition.getId(), "string", "text"));
        }

        String text = (String) rawText;

        return new UppercaseTextTask(text);
    }
}