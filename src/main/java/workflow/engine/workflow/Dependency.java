package workflow.engine.workflow;

import java.util.Objects;

public class Dependency {
    private final String prerequisiteTaskId;
    private final String dependentTaskId;

    public Dependency(String prerequisiteTaskId, String dependentTaskId) {
        if (prerequisiteTaskId == null || prerequisiteTaskId.isBlank()) {
            throw new IllegalArgumentException("Prerequisite task id cannot be null or blank");
        }

        if (dependentTaskId == null || dependentTaskId.isBlank()) {
            throw new IllegalArgumentException("Dependent task id cannot be null or blank");
        }

        this.prerequisiteTaskId = prerequisiteTaskId;
        this.dependentTaskId = dependentTaskId;
    }

    public String getPrerequisiteTaskId() {
        return prerequisiteTaskId;
    }

    public String getDependentTaskId() {
        return dependentTaskId;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof Dependency)) {
            return false;
        }

        Dependency dependency = (Dependency) object;

        return (prerequisiteTaskId.equals(dependency.prerequisiteTaskId) && dependentTaskId.equals(dependency.dependentTaskId));
    }

    @Override
    public int hashCode() {
        return Objects.hash(prerequisiteTaskId, dependentTaskId);
    }
}