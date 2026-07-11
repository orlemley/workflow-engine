package engine.task.tasks;

import java.util.Map;

import engine.task.ConfigErrors;
import engine.workflow.TaskDefinition;
import engine.task.WorkflowTask;
import engine.task.TaskFactory;

public class ReplaceTextTaskFactory implements TaskFactory {
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();
        String taskId = definition.getId();;

        Object rawText = config.get("text");

        if (!(rawText instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "text"));
        }

        Object rawTarget = config.get("target");

        if (!(rawTarget instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "target"));
        }

        Object rawReplacement = config.get("replacement");

        if (!(rawReplacement instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "replacement"));
        }

        String text = (String) rawText;
        String target = (String) rawTarget;
        String replacement = (String) rawReplacement;

        return new ReplaceTextTask(text, target, replacement);
    }
}