package workflow.engine;

import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.state.WorkflowRunSnapshot;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class WorkflowRunOperationResult {
    private final WorkflowRunSnapshot workflowRunSnapshot;
    private final Map<String, TaskRunSnapshot> taskRunSnapshots;

    public WorkflowRunOperationResult(WorkflowRunSnapshot workflowRunSnapshot, Map<String, TaskRunSnapshot> taskRunSnapshots) {
        if (workflowRunSnapshot == null) {
            throw new IllegalArgumentException("Workflow run snapshot cannot be null");
        }

        if (taskRunSnapshots == null) {
            throw new IllegalArgumentException("Task run snapshots map cannot be null");
        }

        this.workflowRunSnapshot = workflowRunSnapshot;
        this.taskRunSnapshots = Collections.unmodifiableMap(new LinkedHashMap<>(taskRunSnapshots));
    }

    public WorkflowRunSnapshot getWorkflowRunSnapshot() {
        return workflowRunSnapshot;
    }

    public Map<String, TaskRunSnapshot> getTaskRunSnapshots() {
        return taskRunSnapshots;
    }
}