package workflow.engine.task.tasks.printmessage;

public class PrintMessageTaskOutput {
    private final String message;

    public PrintMessageTaskOutput(String message) {
        if (message == null) {
            throw new IllegalArgumentException("Message cannot be null");
        }

        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}