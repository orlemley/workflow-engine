package engine.validation;

import engine.workflow.Dependency;
import engine.workflow.Workflow;
import engine.workflow.TaskDefinition;
import engine.task.TaskRegistry;
import java.util.HashSet;
import java.util.Set;

public class WorkflowValidator {
    private final TaskRegistry taskRegistry;

    public WorkflowValidator(TaskRegistry taskRegistry) {
        this.taskRegistry = taskRegistry;
    }

    public void validate(Workflow workflow) {
        if (workflow == null) {
            throw new IllegalArgumentException("Workflow cannot be null");
        }

        validateDependenciesReferenceExistingTasks(workflow);
        validateNoSelfDependencies(workflow);
        validateNoDuplicateDependencies(workflow);
        validateAllTaskTypesRegistered(workflow);
    }

    private void validateDependenciesReferenceExistingTasks(Workflow workflow) {
        Set<String> taskIds = workflow.getTaskDefinitions().keySet();

        for (Dependency dependency : workflow.getDependencies()) {
            String fromTaskId = dependency.getFromTaskId();
            if (!(taskIds.contains(fromTaskId))) {
                throw new IllegalArgumentException("Dependency references missing from-task: " + dependency.getFromTaskId());
            }

            String toTaskId = dependency.getToTaskId();
            if (!(taskIds.contains(toTaskId))) {
                throw new IllegalArgumentException("Dependency references missing to-task: " + dependency.getToTaskId());
            }
        }
    }

    private void validateNoSelfDependencies(Workflow workflow) {
        for (Dependency dependency : workflow.getDependencies()) {
            if (dependency.getFromTaskId().equals(dependency.getToTaskId())) {
                throw new IllegalArgumentException("Task cannot depend on itself: " + dependency.getFromTaskId());
            }
        }
    }

    private void validateNoDuplicateDependencies(Workflow workflow) {
        Set<String> seen = new HashSet<>();

        for (Dependency dependency : workflow.getDependencies()) {
            String key = dependency.getFromTaskId() + "->" + dependency.getToTaskId();

            if (seen.contains(key)) {
                throw new IllegalArgumentException("Duplicate dependency: " + key);
            }

            seen.add(key);
        }
    }

    private void validateAllTaskTypesRegistered(Workflow workflow) {
        for (TaskDefinition taskDefinition : workflow.getTaskDefinitions().values()) {
            if (!(taskRegistry.hasRegistered(taskDefinition.getType()))) {
                throw new IllegalArgumentException("Task '" + taskDefinition.getId() + "' has unregistered task type: " + taskDefinition.getType());
            }
        }
    }
}