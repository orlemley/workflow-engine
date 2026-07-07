package engine.task;

public class TaskResult {
    private final boolean success;
    private final Object output;
    private final String message;

    private TaskResult(boolean success, Object output, String message) {
        this.success = success;
        this.output = output;
        this.message = message;
    }

    public static TaskResult success(Object output) {
        return new TaskResult(true, output, null);
    }

    public static TaskResult failure(String message) {
        return new TaskResult(false, null, message);
    }

    public boolean isSuccess() {
        return success;
    }

    public Object getOutput() {
        return output;
    }

    public String getMessage() {
        return message;
    }
}