package engine.workflow;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Workflow {
    private final String id;
    private final Map<String, TaskDefinition> taskDefinitions = new LinkedHashMap<>();
    private final List<Dependency> dependencies = new ArrayList<>();

    public Workflow(String id) {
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

        if (taskDefinitions.containsKey(taskDefinition.getId())) {
            throw new IllegalArgumentException(
                    "Duplicate task id: " + taskDefinition.getId()
            );
        }

        taskDefinitions.put(taskDefinition.getId(), taskDefinition);
    }

    public void addDependency(String fromTaskId, String toTaskId) {
        dependencies.add(new Dependency(fromTaskId, toTaskId));
    }

    public Map<String, TaskDefinition> getTaskDefinitions() {
        return Map.copyOf(taskDefinitions);
    }

    public List<Dependency> getDependencies() {
        return List.copyOf(dependencies);
    }
}