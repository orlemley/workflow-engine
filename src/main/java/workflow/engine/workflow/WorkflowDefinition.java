package workflow.engine.workflow;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

public class WorkflowDefinition {
    private final String id;
    private final Map<String, TaskDefinition> taskDefinitions = new LinkedHashMap<>();
    private final List<Dependency> dependencies = new ArrayList<>();

    public WorkflowDefinition(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        this.id = id;
    }

    public String getId() {
        return id;
    }

    public void addTask(TaskDefinition taskDefinition) {
        if (taskDefinition == null) {
            throw new IllegalArgumentException("Task definition cannot be null");
        }

        String taskId = taskDefinition.getId();

        if (taskDefinitions.containsKey(taskId)) {
            throw new IllegalArgumentException("Duplicate task id: " + taskId);
        }

        taskDefinitions.put(taskId, taskDefinition);
    }

    public void addDependency(String prerequisiteTaskId, String dependentTaskId) {
        dependencies.add(new Dependency(prerequisiteTaskId, dependentTaskId));
    }

    public Map<String, TaskDefinition> getTaskDefinitions() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(taskDefinitions));
    }

    public List<Dependency> getDependencies() {
        return List.copyOf(dependencies);
    }
}