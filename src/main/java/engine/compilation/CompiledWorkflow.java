package engine.compilation;

import java.util.*;

public class CompiledWorkflow {
    private final String id;
    private final Map<String, CompiledTask> compiledTasks;
    private final Map<String, Set<String>> predecessors;
    private final Map<String, Set<String>> successors;
    private final List<String> topologicalOrder;

    public CompiledWorkflow(String id, Map<String, CompiledTask> compiledTasks, Map<String, Set<String>> predecessors, Map<String, Set<String>> successors, List<String> topologicalOrder) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Id cannot be null or blank");
        }

        if (compiledTasks == null || compiledTasks.isEmpty()) {
            throw new IllegalArgumentException("Compiled tasks cannot be null or empty");
        }

        if (predecessors == null) {
            throw new IllegalArgumentException("Predecessors cannot be null");
        }

        if (successors == null) {
            throw new IllegalArgumentException("Successors cannot be null");
        }

        if (topologicalOrder == null || topologicalOrder.isEmpty()) {
            throw new IllegalArgumentException("Topological order cannot be null or empty");
        }

        this.id = id;
        this.compiledTasks = compiledTasks;
        this.predecessors = predecessors;
        this.successors =successors;
        this.topologicalOrder = topologicalOrder;
    }

    public String getId() {
        return id;
    }

    public Map<String, CompiledTask> getCompiledTasks() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(compiledTasks));
    }

    public Map<String, Set<String>> getPredecessors() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(predecessors));
    }

    public Map<String, Set<String>> getSuccessors() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(successors));
    }

    public List<String> getTopologicalOrder() {
        return List.copyOf(topologicalOrder);
    }
}