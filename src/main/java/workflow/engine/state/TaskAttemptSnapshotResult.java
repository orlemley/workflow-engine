package workflow.engine.state;

public class TaskAttemptSnapshotResult {
    private final TaskRunSnapshot taskRunSnapshot;
    private final TaskAttemptSnapshot taskAttemptSnapshot;

    public TaskAttemptSnapshotResult(TaskRunSnapshot taskRunSnapshot, TaskAttemptSnapshot taskAttemptSnapshot) {
        if (taskRunSnapshot == null) {
            throw new IllegalArgumentException("Task run snapshot cannot be null");
        }

        if (taskAttemptSnapshot == null) {
            throw new IllegalArgumentException("Task attempt snapshot cannot be null");
        }

        this.taskRunSnapshot = taskRunSnapshot;
        this.taskAttemptSnapshot = taskAttemptSnapshot;
    }

    public TaskRunSnapshot getTaskRunSnapshot() {
        return taskRunSnapshot;
    }

    public TaskAttemptSnapshot getTaskAttemptSnapshot() {
        return taskAttemptSnapshot;
    }
}