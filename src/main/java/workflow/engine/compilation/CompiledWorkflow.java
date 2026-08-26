package workflow.engine.compilation;

import workflow.engine.workflow.Dependency;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Collections;

public class CompiledWorkflow {
    private final String id;
    private final Map<String, CompiledTask> compiledTasks;
    private final Set<Dependency> dependencies;
    private final Map<String, Set<String>> predecessors;
    private final Map<String, Set<String>> successors;
    private final Set<String> rootTaskIds;
    private final List<String> topologicalOrder;

    public CompiledWorkflow(String id, Map<String, CompiledTask> compiledTasks, Set<Dependency> dependencies, Map<String, Set<String>> predecessors, Map<String, Set<String>> successors, Set<String> rootTaskIds, List<String> topologicalOrder) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Id cannot be null or blank");
        }

        if (compiledTasks == null || compiledTasks.isEmpty()) {
            throw new IllegalArgumentException("Compiled tasks cannot be null or empty");
        }

        if (dependencies == null) {
            throw new IllegalArgumentException("Dependencies cannot be null");
        }

        if (predecessors == null) {
            throw new IllegalArgumentException("Predecessors cannot be null");
        }

        if (successors == null) {
            throw new IllegalArgumentException("Successors cannot be null");
        }

        if (rootTaskIds == null) {
            throw new IllegalArgumentException("Root task ids cannot be null");
        }

        if (topologicalOrder == null || topologicalOrder.isEmpty()) {
            throw new IllegalArgumentException("Topological order cannot be null or empty");
        }

        this.id = id;
        this.compiledTasks = Collections.unmodifiableMap(new LinkedHashMap<>(compiledTasks));
        this.dependencies = Collections.unmodifiableSet(new LinkedHashSet<>(dependencies));
        this.predecessors = immutableSetMapCopy(new LinkedHashMap<>(predecessors));
        this.successors = immutableSetMapCopy(new LinkedHashMap<>(successors));
        this.rootTaskIds = Collections.unmodifiableSet(new LinkedHashSet<>(rootTaskIds));
        this.topologicalOrder = List.copyOf(topologicalOrder);
    }

    private static Map<String, Set<String>> immutableSetMapCopy(Map<String, Set<String>> setMap) {
        Map<String, Set<String>> copyMap = new LinkedHashMap<>();

        for (Map.Entry<String, Set<String>> entry : setMap.entrySet()) {
            String taskId = entry.getKey();

            if (taskId == null) {
                throw new IllegalStateException("Predecessors/Successors map cannot contain a null task id");
            }

            Set<String> relatedTaskIds = entry.getValue();

            if (relatedTaskIds == null) {
                throw new IllegalStateException("Predecessors/Successors map cannot contain a null task ids set");
            }

            copyMap.put(taskId, Collections.unmodifiableSet(new LinkedHashSet<>(relatedTaskIds)));
        }

        return Collections.unmodifiableMap(copyMap);
    }

    public String getId() {
        return id;
    }

    public Map<String, CompiledTask> getCompiledTasks() {
        return compiledTasks;
    }

    public Set<Dependency> getDependencies() {
        return dependencies;
    }

    public Map<String, Set<String>> getPredecessors() {
        return predecessors;
    }

    public Map<String, Set<String>> getSuccessors() {
        return successors;
    }

    public Set<String> getRootTaskIds() {
        return rootTaskIds;
    }

    public List<String> getTopologicalOrder() {
        return topologicalOrder;
    }
}