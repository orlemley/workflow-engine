package engine.compilation;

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
}