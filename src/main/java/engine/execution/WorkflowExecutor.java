package engine.execution;

import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Collections;
import engine.task.TaskRegistry;
import engine.task.TaskType;
import engine.task.TaskTypeRegistration;
import engine.resolution.TaskInputResolver;
import engine.compilation.CompiledTask;
import engine.compilation.CompiledWorkflow;
import engine.state.TaskState;
import engine.state.WorkflowState;

public class WorkflowExecutor {
    private final TaskRegistry taskRegistry;
    private final TaskInputResolver inputResolver;
    private final TaskExecutor taskExecutor;

    public WorkflowExecutor(TaskRegistry taskRegistry, TaskInputResolver inputResolver, TaskExecutor taskExecutor) {
        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (inputResolver == null) {
            throw new IllegalArgumentException("Input resolver cannot be null");
        }

        if (taskExecutor == null) {
            throw new IllegalArgumentException("Task executor cannot be null");
        }

        this.taskRegistry = taskRegistry;
        this.inputResolver = inputResolver;
        this.taskExecutor = taskExecutor;
    }

    public WorkflowExecutionResult execute(CompiledWorkflow compiledWorkflow) {
        if (compiledWorkflow == null) {
            throw new IllegalArgumentException("Compiled workflow cannot be null");
        }

        WorkflowState workflowState = new WorkflowState(compiledWorkflow);

        for (String taskId : compiledWorkflow.getTopologicalOrder()) {
            executeTask(compiledWorkflow, taskId, workflowState);
        }

        return WorkflowExecutionResult.from(compiledWorkflow.getId(), workflowState);
    }

    private void executeTask(CompiledWorkflow compiledWorkflow, String taskId, WorkflowState workflowState) {
        Set<String> unsuccessfulPredecessors = findUnsuccessfulPredecessors(compiledWorkflow, taskId, workflowState);

        if (!(unsuccessfulPredecessors.isEmpty())) {
            TaskExecutionResult result = TaskExecutionResult.skipped(taskId, "Skipped because prerequisite tasks did not succeed: " + unsuccessfulPredecessors);

            workflowState.markFinalState(result);

            return;
        }

        CompiledTask compiledTask = compiledWorkflow.getCompiledTasks().get(taskId);

        if (compiledTask == null) {
            throw new IllegalStateException("Compiled workflow does not contain compiled task '" + taskId + "'");
        }

        workflowState.markReady(taskId);
        workflowState.markRunning(taskId);

        TaskExecutionResult taskExecutionResult;

        try {
            TaskType taskType = compiledTask.getType();

            TaskTypeRegistration<?, ?> registration = taskRegistry.getRegistration(taskType);

            taskExecutionResult = executeTypedTask(compiledTask, registration, workflowState);
        } catch (Exception exception) {
            taskExecutionResult = TaskExecutionResult.failure(taskId, 0, exception);
        }

        workflowState.markFinalState(taskExecutionResult);
    }

    private Set<String> findUnsuccessfulPredecessors(CompiledWorkflow workflow, String taskId, WorkflowState workflowState) {
        Set<String> predecessors = workflow.getPredecessors().getOrDefault(taskId, Set.of());

        Set<String> unsuccessfulPredecessors = new LinkedHashSet<>();

        for (String predecessorTaskId : predecessors) {
            TaskState taskState = workflowState.getTaskState(predecessorTaskId);

            if (taskState != TaskState.SUCCEEDED) {
                unsuccessfulPredecessors.add(predecessorTaskId);
            }
        }

        return Collections.unmodifiableSet(new LinkedHashSet<>(unsuccessfulPredecessors));
    }

    private <I, O> TaskExecutionResult executeTypedTask(CompiledTask compiledTask, TaskTypeRegistration<I, O> registration, WorkflowState workflowState) {
        Map<String, Object> resolvedInput = inputResolver.resolve(compiledTask.getCompiledTaskInput(), workflowState);

        ValueValidator valueValidator = new ValueValidator();

        valueValidator.validate(compiledTask.getTaskId() + ".input", resolvedInput, registration.getInputSchema());

        I mappedInput = registration.getInputMapper().map(resolvedInput);

        return taskExecutor.execute(compiledTask.getTaskId(), mappedInput, compiledTask.getRetryPolicy(), registration);
    }
}