package workflow.engine.task.tasks.jsoncreate;

public class JsonCreateTaskInput {
    private final Object value;

    public JsonCreateTaskInput(Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Json create value cannot be null");
        }

        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}