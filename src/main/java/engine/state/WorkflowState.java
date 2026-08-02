package engine.state;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;
import engine.execution.TaskExecutionResult;
import engine.compilation.CompiledWorkflow;

public class WorkflowState {
    private final Map<String, TaskRunStatus> taskStates;
    private final Map<String, TaskExecutionResult> results;

    public WorkflowState(CompiledWorkflow workflow) {
        if (workflow == null) {
            throw new IllegalArgumentException("Compiled workflow cannot be null");
        }

        Map<String, TaskRunStatus> initialStates = new LinkedHashMap<>();

        for (String taskId : workflow.getCompiledTasks().keySet()) {
            initialStates.put(taskId, TaskRunStatus.PENDING);
        }

        this.taskStates = initialStates;
        this.results = new LinkedHashMap<>();
    }

    public TaskRunStatus getTaskState(String taskId) {
        TaskRunStatus state = taskStates.get(taskId);

        if (state == null) {
            throw new IllegalArgumentException("Unknown task id: " + taskId);
        }

        return state;
    }

    public void markReady(String taskId) {
        changeStatus(taskId, TaskRunStatus.PENDING, TaskRunStatus.READY);
    }

    public void markRunning(String taskId) {
        changeStatus(taskId, TaskRunStatus.READY, TaskRunStatus.RUNNING);
    }

    public void markFinalState(TaskExecutionResult taskExecutionResult) {
        if (taskExecutionResult == null) {
            throw new IllegalStateException("Task execution result cannot be null");
        }

        String taskId = taskExecutionResult.getTaskId();

        TaskRunStatus currentState = getTaskState(taskId);

        TaskRunStatus finalState = TaskRunStatus.from(taskExecutionResult.getStatus());

        switch (finalState) {
            case SUCCEEDED, FAILED, CANCELLED:
                if (currentState != TaskRunStatus.RUNNING) {
                    throw new IllegalStateException("Task '" + taskId + "' cannot be marked finished because it is currently " + currentState);
                }
                break;
            case SKIPPED:
                if (currentState != TaskRunStatus.PENDING && currentState != TaskRunStatus.READY) {
                    throw new IllegalStateException("Task '" + taskId + "' cannot be skipped because it is currently " + currentState);
                }
                break;
            default:
                throw new IllegalStateException("Task '" + taskId + "' produced unknown final task state: " + finalState);
        }

        taskStates.put(taskId, finalState);

        results.put(taskId, taskExecutionResult);
    }

    public TaskExecutionResult getTaskExecutionResult(String taskId) {
        return results.get(taskId);
    }

    public Map<String, TaskRunStatus> getTaskStates() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(taskStates));
    }

    public Map<String, TaskExecutionResult> getResults() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(results));
    }

    private void changeStatus(String taskId, TaskRunStatus expectedState, TaskRunStatus newState) {
        TaskRunStatus currentState = getTaskState(taskId);

        if (currentState != expectedState) {
            throw new IllegalStateException("Cannot change task '" + taskId + "' from " + expectedState + " to " + newState + " because " + taskId + " is currently " + currentState);
        }

        taskStates.put(taskId, newState);
    }
}