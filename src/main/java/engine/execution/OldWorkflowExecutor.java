package engine.execution;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import engine.compilation.OldCompiledWorkflow;
import engine.task.OldTaskRegistry;
import engine.workflow.WorkflowDefinition;
import engine.task.TaskContext;
import engine.workflow.TaskDefinition;
import engine.task.WorkflowTask;
import engine.resolution.TaskOutputConverter;

public class OldWorkflowExecutor {
    private final OldTaskRegistry taskRegistry;
    private final OldTaskExecutor taskExecutor;
    private final TaskOutputConverter taskOutputConverter;

    public OldWorkflowExecutor(OldTaskRegistry taskRegistry, OldTaskExecutor taskExecutor, TaskOutputConverter taskOutputConverter) {
        if (taskRegistry == null) {
            throw new IllegalArgumentException("Task registry cannot be null");
        }

        if (taskExecutor == null) {
            throw new IllegalArgumentException("Task executor cannot be null");
        }

        if (taskOutputConverter == null) {
            throw new IllegalArgumentException("Task output converter cannot be null");
        }

        this.taskRegistry = taskRegistry;
        this.taskExecutor = taskExecutor;
        this.taskOutputConverter = taskOutputConverter;
    }

    public WorkflowExecutionResult execute(OldCompiledWorkflow compiledWorkflow) {
        if (compiledWorkflow ==  null) {
            throw new IllegalArgumentException("Execution planner cannot be null");
        }

        if (compiledWorkflow.getWorkflow() == null) {
            throw new IllegalArgumentException("Workflow cannot be null");
        }

        WorkflowDefinition workflowDefinition = compiledWorkflow.getWorkflow();
        TaskContext context = new TaskContext();
        List<TaskExecutionResult> taskExecutionResults = new ArrayList<>();
        List<String> executionOrder = compiledWorkflow.getExecutionOrder();

        for (String taskId : executionOrder) {
            TaskDefinition definition = workflowDefinition.getTaskDefinitions().get(taskId);

            if (definition == null) {
                taskExecutionResults.add(TaskExecutionResult.failure(taskId, 1, "No task definition found."));
                addSkippedTasks(executionOrder, taskExecutionResults, taskId, "Skipped because definition for task '" + taskId + "' was null");
                return new WorkflowExecutionResult(
                        workflowDefinition.getId(),
                        WorkflowStatus.FAILED,
                        taskExecutionResults
                );
            }

            Map<String, Object> resolvedConfig = taskOutputConverter.convertConfig(definition.getConfig(), context);

            TaskDefinition convertedDefinition =  new TaskDefinition(
                    definition.getId(),
                    definition.getType(),
                    resolvedConfig,
                    definition.getRetryPolicy()
            );

            WorkflowTask task = taskRegistry.createTask(convertedDefinition);
            TaskExecutionResult result = taskExecutor.execute(taskId, task, context, definition.getRetryPolicy());
            taskExecutionResults.add(result);

            if (result.getStatus() == TaskStatus.SUCCESS) {
                context.putOutput(taskId, result.getOutput());
            } else if (result.getStatus() == TaskStatus.CANCELLED) {
                addSkippedTasks(executionOrder, taskExecutionResults, taskId, "Skipped because workflow execution was cancelled");
                return new WorkflowExecutionResult(
                        workflowDefinition.getId(),
                        WorkflowStatus.CANCELLED,
                        taskExecutionResults
                );
            } else {
                addSkippedTasks(executionOrder, taskExecutionResults, taskId, "Skipped because task '" + taskId + "' failure");
                return new WorkflowExecutionResult(
                        workflowDefinition.getId(),
                        WorkflowStatus.FAILED,
                        taskExecutionResults
                );
            }
        }

        return new WorkflowExecutionResult(
                workflowDefinition.getId(),
                WorkflowStatus.SUCCESS,
                taskExecutionResults
        );
    }

    private void addSkippedTasks(List<String> executionOrder, List<TaskExecutionResult> taskExecutionResults, String stoppedTaskId, String message) {
        boolean pastStoppedTaskId = false;

        for (String taskId : executionOrder) {
            if (taskId.equals(stoppedTaskId)) {
                pastStoppedTaskId = true;
                continue;
            }

            if (pastStoppedTaskId) {
                taskExecutionResults.add(TaskExecutionResult.skipped(taskId, message));
            }
        }
    }
}