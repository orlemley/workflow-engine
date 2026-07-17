package engine.task;

public class TaskType {
    private final String type;
    private final int version;

    public TaskType(String type, Integer version) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("Type cannot be null or blank");
        }

        if (!(version == null) && version < 1) {
            throw new IllegalArgumentException("Version cannot be less than 1");
        }

        this.type = type;
        this.version = version == null ? 1 : version;
    }

    public String getName() {
        return type;
    }

    public Integer getVersion() {
        return version;
    }

    @Override
    public String toString() {
        return type + "(" + version + ")";
    }
}