package engine.task;

import java.util.HashMap;
import java.util.Map;

public class TaskContext {
    private final Map<String, Object> outputs = new HashMap<>();

    public void putOutput(String taskId, Object output) {
        outputs.put(taskId, output);
    }

    public Object getOutput(String taskId) {
        return outputs.get(taskId);
    }

    public boolean containsTaskId(String taskId) {
        return outputs.containsKey(taskId);
    }
}