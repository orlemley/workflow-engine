package workflow.engine.state.database.json;

public class TaskTypeJson {
    public String name;
    public int version;

    public TaskTypeJson(String name, int version) {
        this.name = name;
        this.version = version;
    }

    public TaskTypeJson() {}
}