package workflow.engine.task;

import java.util.Objects;

public class TaskType {
    private final String name;
    private final int version;

    public TaskType(String name, Integer version) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Type cannot be null or blank");
        }

        if (!(version == null) && version < 1) {
            throw new IllegalArgumentException("Version cannot be less than 1");
        }

        this.name = name;
        this.version = version == null ? 1 : version;
    }

    public String getName() {
        return name;
    }

    public Integer getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof TaskType)) {
            return false;
        }

        TaskType taskType = (TaskType) object;

        return (version == taskType.version && name.equals(taskType.name));
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, version);
    }

    @Override
    public String toString() {
        return name + "(" + version + ")";
    }
}