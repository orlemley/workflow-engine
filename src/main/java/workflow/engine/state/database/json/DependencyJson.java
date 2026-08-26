package workflow.engine.state.database.json;

public class DependencyJson {
    public String prerequisiteTaskId;
    public String dependentTaskId;

    public DependencyJson(String prerequisiteTaskId, String dependentTaskId) {
        this.prerequisiteTaskId = prerequisiteTaskId;
        this.dependentTaskId = dependentTaskId;
    }

    public DependencyJson() {}
}