package workflow.engine.task.tasks.jsonextract;

public class JsonExtractTaskOutput {
    private final Object value;

    public JsonExtractTaskOutput(Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Json extract value cannot be null");
        }

        this.value = value;
    }

    public Object getValue() {
        return value;
    }
}