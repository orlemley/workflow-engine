package engine.validation;

import engine.workflow.Dependency;
import engine.workflow.WorkflowDefinition;
import engine.workflow.TaskDefinition;
import engine.task.OldTaskRegistry;
import java.util.HashSet;
import java.util.Set;

public class WorkflowValidator {
    private final OldTaskRegistry taskRegistry;

    public WorkflowValidator(OldTaskRegistry taskRegistry) {
        this.taskRegistry = taskRegistry;
    }

    public void validate(WorkflowDefinition workflowDefinition) {
        if (workflowDefinition == null) {
            throw new IllegalArgumentException("Workflow cannot be null");
        }

        validateDependenciesReferenceExistingTasks(workflowDefinition);
        validateNoSelfDependencies(workflowDefinition);
        validateNoDuplicateDependencies(workflowDefinition);
        validateAllTaskTypesRegistered(workflowDefinition);
    }

    private void validateDependenciesReferenceExistingTasks(WorkflowDefinition workflowDefinition) {
        Set<String> taskIds = workflowDefinition.getTaskDefinitions().keySet();

        for (Dependency dependency : workflowDefinition.getDependencies()) {
            String fromTaskId = dependency.getPrerequisiteTaskId();
            if (!(taskIds.contains(fromTaskId))) {
                throw new IllegalArgumentException("Dependency references missing from-task: " + dependency.getPrerequisiteTaskId());
            }

            String toTaskId = dependency.getDependentTaskId();
            if (!(taskIds.contains(toTaskId))) {
                throw new IllegalArgumentException("Dependency references missing to-task: " + dependency.getDependentTaskId());
            }
        }
    }

    private void validateNoSelfDependencies(WorkflowDefinition workflowDefinition) {
        for (Dependency dependency : workflowDefinition.getDependencies()) {
            if (dependency.getPrerequisiteTaskId().equals(dependency.getDependentTaskId())) {
                throw new IllegalArgumentException("Task cannot depend on itself: " + dependency.getPrerequisiteTaskId());
            }
        }
    }

    private void validateNoDuplicateDependencies(WorkflowDefinition workflowDefinition) {
        Set<String> seen = new HashSet<>();

        for (Dependency dependency : workflowDefinition.getDependencies()) {
            String key = dependency.getPrerequisiteTaskId() + "->" + dependency.getDependentTaskId();

            if (seen.contains(key)) {
                throw new IllegalArgumentException("Duplicate dependency: " + key);
            }

            seen.add(key);
        }
    }

    private void validateAllTaskTypesRegistered(WorkflowDefinition workflowDefinition) {
        for (TaskDefinition taskDefinition : workflowDefinition.getTaskDefinitions().values()) {
            if (!(taskRegistry.hasRegistered(taskDefinition.getType()))) {
                throw new IllegalArgumentException("Task '" + taskDefinition.getId() + "' has unregistered task type: " + taskDefinition.getType());
            }
        }
    }
}