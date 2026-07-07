package engine.workflow;

public class Dependency {
    private final String fromTaskId;
    private final String toTaskId;

    public Dependency(String fromTaskId, String toTaskId) {
        if (fromTaskId == null || fromTaskId.isBlank()) {
            throw new IllegalArgumentException("From task id cannot be null or blank");
        }

        if (toTaskId == null || toTaskId.isBlank()) {
            throw new IllegalArgumentException("To task id cannot be null or blank");
        }

        this.fromTaskId = fromTaskId;
        this.toTaskId = toTaskId;
    }

    public String getFromTaskId() {
        return fromTaskId;
    }

    public String getToTaskId() {
        return toTaskId;
    }
}