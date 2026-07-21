package engine.compilation;

import java.util.Objects;

public class OutputReference {
    private final String taskId;
    private final String outputName;

    public OutputReference(String taskId, String outputName) {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("Task id cannot be null or blank");
        }

        if (outputName == null || outputName.isBlank()) {
            throw new IllegalArgumentException("Output name cannot be null or blank");
        }

        this.taskId = taskId;
        this.outputName = outputName;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getOutputName() {
        return outputName;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof OutputReference)) {
            return false;
        }

        OutputReference outputReference = (OutputReference) object;

        return taskId.equals(outputReference.taskId)
                && outputName.equals(outputReference.outputName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(taskId, outputName);
    }

    @Override
    public String toString() {
        return taskId + "." + outputName;
    }
}