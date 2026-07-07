package engine.graph;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.Queue;
import engine.workflow.Workflow;
import engine.workflow.Dependency;

public class TopologicalSorter {
    public List<String> sort(Workflow workflow) {
        Map<String, Integer> inCounts = new HashMap<>();
        Map<String, List<String>> nextLists = new HashMap<>();

        for (String taskId : workflow.getTaskDefinitions().keySet()) {
            inCounts.put(taskId, 0);
            nextLists.put(taskId, new ArrayList<>());
        }

        for (Dependency dependency : workflow.getDependencies()) {
            String fromTaskId = dependency.getFromTaskId();
            String toTaskId = dependency.getToTaskId();

            nextLists.get(fromTaskId).add(toTaskId);
            inCounts.put(toTaskId, inCounts.get(toTaskId) + 1);
        }

        Queue<String> availableTasks = new ArrayDeque<>();

        for (Map.Entry<String, Integer> entry : inCounts.entrySet()) {
            if (entry.getValue() == 0) {
                availableTasks.add(entry.getKey());
            }
        }

        List<String> executionOrder = new ArrayList<>();

        while (!(availableTasks.isEmpty())) {
            String currentTaskId = availableTasks.remove();
            executionOrder.add(currentTaskId);

            for (String nextTaskId : nextLists.get(currentTaskId)) {
                inCounts.put(nextTaskId, inCounts.get(nextTaskId) - 1);

                if (inCounts.get(nextTaskId) == 0) {
                    availableTasks.add(nextTaskId);
                }
            }
        }

        if (executionOrder.size() != workflow.getTaskDefinitions().size()) {
            throw new IllegalArgumentException("Workflow contains a cycle");
        }

        return executionOrder;
    }
}