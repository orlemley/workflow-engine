package engine.task;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.Collections;

public final class TaskRegistry {

    private final Map<TaskType, TaskTypeRegistration<?, ?>> registrations;

    public TaskRegistry(Map<TaskType, TaskTypeRegistration<?, ?>> registrations) {
        if (registrations == null) {
            throw new IllegalArgumentException("Registrations cannot be null");
        }

        this.registrations = Collections.unmodifiableMap(new LinkedHashMap<>(registrations));
    }

    public boolean hasRegistered(TaskType type) {
        if (type == null) {
            throw new IllegalArgumentException("Task type cannot be null");
        }

        return registrations.containsKey(type);
    }

    public TaskTypeRegistration<?, ?> getRegistration(TaskType type) {
        if (type == null) {
            throw new IllegalArgumentException("Task type cannot be null");
        }

        TaskTypeRegistration<?, ?> registration = registrations.get(type);

        if (registration ==  null) {
            throw new IllegalArgumentException("Task registry does not contain type: " + type.getName() + " Version " + type.getName());
        }

        return registration;
    }

    public Set<TaskType> getRegisteredTaskTypes() {
        return registrations.keySet();
    }
}