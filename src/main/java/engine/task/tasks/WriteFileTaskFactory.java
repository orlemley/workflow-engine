package engine.task.tasks;

import java.util.Map;
import java.nio.file.Path;

import engine.task.ConfigErrors;
import engine.workflow.TaskDefinition;
import engine.task.WorkflowTask;
import engine.task.TaskFactory;

public class WriteFileTaskFactory implements TaskFactory {
    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();
        String taskId = definition.getId();

        Object rawPathString = config.get("path");

        if (!(rawPathString instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "path"));
        }

        Object rawText = config.get("text");

        if (!(rawText instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "text"));
        }

        Object rawMode = config.get("mode");

        if (!(rawMode instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "mode"));
        }

        String mode = (String) rawMode;
        String text = (String) rawText;
        Path path = Path.of((String) rawPathString);

        return new WriteFileTask(path, text, mode);
    }
}