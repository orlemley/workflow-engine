package engine.task.tasks;

import java.util.List;
import java.util.Map;
import java.nio.file.Path;

import engine.task.ConfigErrors;
import engine.workflow.TaskDefinition;
import engine.task.WorkflowTask;
import engine.task.TaskFactory;

public class ReadFileTaskFactory implements TaskFactory {
    private static final List<String> allowedModes = List.of("write", "append");

    public WorkflowTask create(TaskDefinition definition) {
        Map<String, Object> config = definition.getConfig();
        String taskId = definition.getId();

        Object rawPathString = config.get("path");

        if (!(rawPathString instanceof String)) {
            throw new IllegalArgumentException(ConfigErrors.wrongValueTypeMessage(taskId, "string", "path"));
        }

        Path path = Path.of((String) rawPathString);

        return new ReadFileTask(path);
    }
}