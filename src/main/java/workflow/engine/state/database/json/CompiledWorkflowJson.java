package workflow.engine.state.database.json;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class CompiledWorkflowJson {
    public String id;
    public Map<String, CompiledTaskJson> compiledTaskJsons;
    public Set<DependencyJson> dependencyJsons;
    public Map<String, Set<String>> predecessors;
    public Map<String, Set<String>> successors;
    public Set<String> rootTaskIds;
    public List<String> topologicalOrder;

    public CompiledWorkflowJson(String id, Map<String, CompiledTaskJson> compiledTaskJsons, Set<DependencyJson> dependencyJsons, Map<String, Set<String>> predecessors, Map<String, Set<String>> successors, Set<String> rootTaskIds, List<String> topologicalOrder) {
        this.id = id;
        this.compiledTaskJsons = compiledTaskJsons;
        this.dependencyJsons = dependencyJsons;
        this.predecessors = predecessors;
        this.successors = successors;
        this.rootTaskIds = rootTaskIds;
        this.topologicalOrder = topologicalOrder;
    }

    public CompiledWorkflowJson() {}
}