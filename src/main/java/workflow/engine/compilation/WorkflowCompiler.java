package workflow.engine.compilation;

import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Collections;
import workflow.engine.graph.TopologicalSorter;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.task.TaskCondition;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskType;
import workflow.engine.task.TaskTypeRegistration;
import workflow.engine.workflow.Dependency;
import workflow.engine.workflow.WorkflowDefinition;
import workflow.engine.workflow.TaskDefinition;

public class WorkflowCompiler {
    private final TaskRegistry taskRegistry;
    private final TopologicalSorter topologicalSorter;
    private final ReferenceCollector referenceCollector;
    private final TaskConditionCompiler taskConditionCompiler;

    public WorkflowCompiler(TaskRegistry taskRegistry, TopologicalSorter topologicalSorter, ReferenceCollector referenceCollector, TaskConditionCompiler taskConditionCompiler) {
        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (topologicalSorter == null) {
            throw new IllegalArgumentException("Topological sorter cannot be null");
        }

        if (referenceCollector == null) {
            throw new IllegalArgumentException("Reference collector cannot be null");
        }

        if (taskConditionCompiler == null) {
            throw new IllegalArgumentException("Task condition compiler cannot be null");
        }

        this.taskRegistry = taskRegistry;
        this.topologicalSorter = topologicalSorter;
        this.referenceCollector = referenceCollector;
        this.taskConditionCompiler = taskConditionCompiler;
    }

    public CompiledWorkflow compile(WorkflowDefinition workflowDefinition) {
        if (workflowDefinition == null) {
            throw new IllegalArgumentException("Workflow definition cannot be null");
        }

        String workflowId = workflowDefinition.getId();

        if (workflowId == null || workflowId.isBlank()) {
            throw new WorkflowCompilationException("Workflow id cannot be null or blank");
        }

        Map<String, TaskDefinition> rawTaskDefinitions = workflowDefinition.getTaskDefinitions();

        if (rawTaskDefinitions == null || rawTaskDefinitions.isEmpty()) {
            throw new WorkflowCompilationException("Workflow '" + workflowId + "' must contain at least one task");
        }

        Map<String, TaskDefinition> validatedTaskDefinitions = validateDefinitions(rawTaskDefinitions);

        Map<String, CompiledTask> compiledTasks = compileTaskDefinitions(validatedTaskDefinitions);

        Set<Dependency> dependencies = compileDependencies(workflowDefinition, compiledTasks);

        Map<String, Map<String, Set<String>>> dependencySetMaps = buildDependencySetMaps(compiledTasks.keySet(), dependencies);

        Map<String, Set<String>> predecessors = dependencySetMaps.get("predecessors");
        Map<String, Set<String>> successors = dependencySetMaps.get("successors");

        Set<String> rootTaskIds = findRootTaskIds(predecessors);

        List<String> topologicalOrder = topologicalSorter.sort(compiledTasks.keySet(), dependencies);

        return new CompiledWorkflow(
                workflowDefinition.getId(),
                compiledTasks,
                dependencies,
                predecessors,
                successors,
                rootTaskIds,
                topologicalOrder
        );
    }

    Map<String, TaskDefinition> validateDefinitions(Map<String, TaskDefinition> rawTaskDefinitions) {
        Map<String, TaskDefinition> validatedTaskDefinitions = new LinkedHashMap<>();

        for (TaskDefinition rawTaskDefinition : rawTaskDefinitions.values()) {
            if (rawTaskDefinition == null) {
                throw new WorkflowCompilationException("Workflow contains a null task definition");
            }

            String taskId = rawTaskDefinition.getId();

            if (taskId == null || taskId.isBlank()) {
                throw new WorkflowCompilationException("Task id cannot be null or blank");
            }

            TaskType taskType = rawTaskDefinition.getType();

            if (taskType == null) {
                throw new WorkflowCompilationException("Task '" + taskId + "' has no task type");
            }

            TaskDefinition previousValue = validatedTaskDefinitions.get(taskId);
            validatedTaskDefinitions.put(taskId, rawTaskDefinition);

            if (previousValue != null) {
                throw new WorkflowCompilationException("Duplicate task id: '" + taskId + "'");
            }
        }

        return validatedTaskDefinitions;
    }

    private Map<String, CompiledTask> compileTaskDefinitions(Map<String, TaskDefinition> taskDefinitions) {
        Map<String, CompiledTask> compiledTasks = new LinkedHashMap<>();

        for (Map.Entry<String, TaskDefinition> entry : taskDefinitions.entrySet()) {
            TaskDefinition taskDefinition = entry.getValue();

            TaskType taskType = taskDefinition.getType();

            if (!(taskRegistry.hasRegistered(taskType))) {
                throw new WorkflowCompilationException("Task type/version not registered in task registry: " + taskType.getName() + " (Version " + taskType.getVersion() + ")");
            }

            String taskId = taskDefinition.getId();

            RetryPolicy retryPolicy = taskDefinition.getRetryPolicy();

            if (retryPolicy == null) {
                throw new WorkflowCompilationException("Retry policy cannot be null: " + taskId);
            }

            if (retryPolicy.getStrategy() == null) {
                throw new WorkflowCompilationException("Retry policy strategy cannot be null: " + taskId);
            }

            if (retryPolicy.getMaxAttempts() < 1) {
                throw new WorkflowCompilationException("Retry policy max attempts cannot be less than 1: " + taskId);
            }

            if (retryPolicy.getInitialDelayMs() < 0) {
                throw new WorkflowCompilationException("Retry policy initial delay ms cannot be less than 0: " + taskId);
            }

            TaskTypeRegistration registration = taskRegistry.getRegistration(taskType);

            TaskInputCompiler taskInputCompiler = registration.getInputCompiler();

            TaskCompilationContext taskCompilationContext = new TaskCompilationContext(taskId, taskDefinitions, taskRegistry);

            CompiledTaskInput compiledTaskInput = taskInputCompiler.compileInput(taskDefinition, taskCompilationContext);

            TaskCondition taskCondition = taskDefinition.getTaskCondition();

            CompiledTaskCondition compiledTaskCondition;

            if (taskCondition == null) {
                compiledTaskCondition = null;
            } else {
                compiledTaskCondition = taskConditionCompiler.compile(taskCondition, taskCompilationContext);
            }

            compiledTasks.put(taskId, new CompiledTask(taskId, taskType, compiledTaskInput, retryPolicy, compiledTaskCondition, taskDefinition.allowsSkippedPredecessors()));
        }

        return compiledTasks;
    }

    private Set<Dependency> compileDependencies(WorkflowDefinition workflowDefinition, Map<String, CompiledTask> compiledTasks) {
        Set<Dependency> compiledDependencies = new LinkedHashSet<>();

        for (Dependency rawDependency : workflowDefinition.getDependencies()) {

            if (rawDependency == null) {
                throw new WorkflowCompilationException("Raw dependency cannot be null");
            }

            String prerequisiteTaskId = rawDependency.getPrerequisiteTaskId();

            if (prerequisiteTaskId == null || prerequisiteTaskId.isBlank()) {
                throw new WorkflowCompilationException("Prerequisite task id cannot be null or blank");
            }

            if (!(compiledTasks.containsKey(prerequisiteTaskId))) {
                throw new WorkflowCompilationException("Dependency references missing prerequisite task '" + prerequisiteTaskId + "'");
            }

            String dependentTaskId = rawDependency.getDependentTaskId();

            if (dependentTaskId == null || dependentTaskId.isBlank()) {
                throw new WorkflowCompilationException("Dependent task id cannot be null or blank");
            }

            if (!(compiledTasks.containsKey(dependentTaskId))) {
                throw new WorkflowCompilationException("Dependency references missing dependent task '" + dependentTaskId + "'");
            }

            if (prerequisiteTaskId.equals(dependentTaskId)) {
                throw new WorkflowCompilationException("Task '" + dependentTaskId + "' cannot depend on itself");
            }

            compiledDependencies.add(rawDependency);
        }

        for (CompiledTask compiledTask : compiledTasks.values()) {
            Set<OutputReference> outputReferences = new LinkedHashSet<>(referenceCollector.collect(compiledTask.getCompiledTaskInput()));

            CompiledTaskCondition compiledTaskCondition = compiledTask.getCompiledTaskCondition();

            if (compiledTaskCondition != null) {
                Set<OutputReference> conditionLeftReferences = referenceCollector.collect(compiledTask.getCompiledTaskCondition().getLeftCompiledValue());
                Set<OutputReference> conditionRightReferences = referenceCollector.collect(compiledTask.getCompiledTaskCondition().getRightCompiledValue());

                outputReferences.addAll(conditionLeftReferences);
                outputReferences.addAll(conditionRightReferences);
            }

            for (OutputReference outputReference : outputReferences) {
                String sourceTaskId = outputReference.getTaskId();

                if (sourceTaskId == null) {
                    throw new WorkflowCompilationException("Output reference source task id cannot be null");
                }

                if (!(compiledTasks.containsKey(sourceTaskId))) {
                    throw new WorkflowCompilationException("Output reference references missing source task '" + sourceTaskId + "'");
                }

                String dependentTaskId = compiledTask.getTaskId();

                if (sourceTaskId.equals(dependentTaskId)) {
                    throw new WorkflowCompilationException("Task '" + dependentTaskId + "' cannot depend on itself");
                }

                compiledDependencies.add(new Dependency(sourceTaskId, dependentTaskId));
            }
        }

        return Collections.unmodifiableSet(new LinkedHashSet<>(compiledDependencies));
    }

    Map<String, Map<String, Set<String>>> buildDependencySetMaps(Set<String> taskIds, Set<Dependency> dependencies) {
        Map<String, Set<String>> predecessors = new LinkedHashMap<>();
        Map<String, Set<String>> successors = new LinkedHashMap<>();

        for (String taskId : taskIds) {
            predecessors.put(taskId, new LinkedHashSet<>());
            successors.put(taskId, new LinkedHashSet<>());
        }

        for (Dependency dependency : dependencies) {
            String prerequisiteTaskId = dependency.getPrerequisiteTaskId();
            String dependentTaskId = dependency.getDependentTaskId();

            predecessors.get(dependentTaskId).add(prerequisiteTaskId);
            successors.get(prerequisiteTaskId).add(dependentTaskId);
        }

        Map<String, Set<String>> predecessorsImmutableSets = new LinkedHashMap<>();

        for (Map.Entry<String, Set<String>> entry : predecessors.entrySet()) {
            predecessorsImmutableSets.put(entry.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue())));
        }

        Map<String, Set<String>> predecessorsImmutableMap = Collections.unmodifiableMap(new LinkedHashMap<>(predecessorsImmutableSets));

        Map<String, Set<String>> successorsImmutableSets = new LinkedHashMap<>();

        for (Map.Entry<String, Set<String>> entry : successors.entrySet()) {
            successorsImmutableSets.put(entry.getKey(), Collections.unmodifiableSet(new LinkedHashSet<>(entry.getValue())));
        }

        Map<String, Set<String>> successorsImmutableMap = Collections.unmodifiableMap(new LinkedHashMap<>(successorsImmutableSets));

        Map<String, Map<String, Set<String>>> dependencySetMaps = new HashMap<>();

        dependencySetMaps.put("predecessors", predecessorsImmutableMap);
        dependencySetMaps.put("successors", successorsImmutableMap);

        return dependencySetMaps;
    }

    private Set<String> findRootTaskIds(Map<String, Set<String>> predecessors) {
        if (predecessors == null) {
            throw new IllegalArgumentException("Predecessors cannot be null");
        }

        Set<String> rootTaskIds = new LinkedHashSet<>();

        for (Map.Entry<String, Set<String>> entry : predecessors.entrySet()) {
            String taskId = entry.getKey();
            Set<String> taskPredecessors = entry.getValue();

            if (taskId == null || taskId.isBlank()) {
                throw new IllegalStateException("Predecessor map contains a null task id key");
            }

            if (taskPredecessors == null) {
                throw new IllegalStateException("Predecessors set cannot be null for task: " + taskId);
            }

            if (taskPredecessors.isEmpty()) {
                rootTaskIds.add(taskId);
            }
        }

        if (rootTaskIds.isEmpty()) {
            throw new WorkflowCompilationException("Workflow contains no root tasks");
        }

        return Collections.unmodifiableSet(new LinkedHashSet<>(rootTaskIds));
    }
}