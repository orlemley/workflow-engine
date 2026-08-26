package workflow.engine.task;

import java.util.LinkedHashMap;
import java.util.Map;

public class TaskRegistryBuilder {
    private final Map<TaskType, TaskTypeRegistration<?, ?>> registrations = new LinkedHashMap<>();

    public TaskRegistryBuilder register(TaskTypeRegistration<?, ?> registration) {
        if (registration == null) {
            throw new IllegalArgumentException("Task type registration cannot be null");
        }

        TaskType type = registration.getType();

        if(registrations.containsKey(type)) {
            throw new IllegalArgumentException("Registration of duplicate task type not allowed: " + type.getName() + "Version " + type.getVersion());
        } else {
            registrations.put(type, registration);
        }

        return this;
    }

    public TaskRegistry buildTaskRegistry() {
        return new TaskRegistry(registrations);
    }
}