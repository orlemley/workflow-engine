package workflow.engine.task.tasks.jsonextract;

public class JsonExtractTaskInput {
    private final String json;
    private final String path;

    public JsonExtractTaskInput(String json, String path) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Json cannot be null or blank");
        }

        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Path cannot be null or blank");
        }

        this.json = json;
        this.path = path;
    }

    public String getJson() {
        return json;
    }

    public String getPath() {
        return path;
    }
}