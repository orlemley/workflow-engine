package engine.task;

import java.util.HashMap;
import java.util.Map;
import engine.workflow.TaskDefinition;

public class OldTaskRegistry {
    private final Map<String, TaskFactory> factories = new HashMap<>();

    public void register(String type, TaskFactory factory) {
        factories.put(type, factory);
    }

    public WorkflowTask createTask(TaskDefinition definition) {
        TaskFactory factory = factories.get(definition.getType());

        if (factory == null) {
            throw new IllegalArgumentException("Unknown task type: " + definition.getType());
        }

        return factory.create(definition);
    }

    public boolean hasRegistered(String type) {
        return factories.containsKey(type);
    }
}