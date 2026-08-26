package workflow.engine.compilation;

import java.util.Map;
import workflow.engine.task.TaskRegistry;
import workflow.engine.workflow.TaskDefinition;

public class TaskCompilationContext {
    private final String currentTaskId;
    private final Map<String, TaskDefinition> taskDefinitions;
    private final TaskRegistry taskRegistry;

    public TaskCompilationContext(String currentTaskId, Map<String, TaskDefinition> taskDefinitions, TaskRegistry taskRegistry) {
        if (currentTaskId == null || currentTaskId.isBlank()) {
            throw new IllegalArgumentException("Current task id cannot be null or blank");
        }

        if (taskDefinitions == null) {
            throw new IllegalArgumentException("Task definitions cannot be null");
        }

        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (!taskDefinitions.containsKey(currentTaskId)) {
            throw new IllegalArgumentException("Current task does not exist in task definitions: " + currentTaskId);
        }

        this.currentTaskId = currentTaskId;
        this.taskDefinitions = Map.copyOf(taskDefinitions);
        this.taskRegistry =  taskRegistry;
    }



    public String getCurrentTaskId() {
        return currentTaskId;
    }

    public Map<String, TaskDefinition> getTaskDefinitions() {
        return taskDefinitions;
    }

    public TaskRegistry getTaskRegistry() {
        return taskRegistry;
    }

    public TaskDefinition getCurrentTaskDefinition() {
        return taskDefinitions.get(currentTaskId);
    }

    public TaskDefinition getTaskDefinition(String taskId) {
        return taskDefinitions.get(taskId);
    }

    public boolean containsTask(String taskId) {
        return taskDefinitions.containsKey(taskId);
    }
}