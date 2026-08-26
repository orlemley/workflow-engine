package workflow.engine.task.tasks.jsoncreate;

public class JsonCreateTaskOutput {
    private final String json;

    public JsonCreateTaskOutput(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Json cannot be null or blank");
        }

        this.json = json;
    }

    public String getJson() {
        return json;
    }
}