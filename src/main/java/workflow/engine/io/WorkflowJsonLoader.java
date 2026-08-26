package workflow.engine.io;

import java.util.List;
import java.io.IOException;
import java.nio.file.Path;
import com.fasterxml.jackson.databind.ObjectMapper;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.policy.RetryStrategy;
import workflow.engine.task.ConditionOperator;
import workflow.engine.task.TaskCondition;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.WorkflowDefinition;
import workflow.engine.workflow.TaskDefinition;

public class WorkflowJsonLoader {
    private final ObjectMapper objectMapper = new ObjectMapper();

    public WorkflowDefinition loadFromFile(Path path) throws IOException {
        WorkflowJson workflowJson = objectMapper.readValue(path.toFile(), WorkflowJson.class);

        return toWorkflow(workflowJson);
    }

    public WorkflowDefinition loadFromJson(String json) throws IOException {
        WorkflowJson workflowJson = objectMapper.readValue(json, WorkflowJson.class);

        return toWorkflow(workflowJson);
    }

    private WorkflowDefinition toWorkflow(WorkflowJson workflowJson) {
        String workflowId = workflowJson.id;

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        List<TaskJson> taskJsons = workflowJson.tasks;

        if (taskJsons == null) {
            throw new IllegalArgumentException("Workflow tasks cannot be null");
        }

        WorkflowDefinition workflowDefinition = new WorkflowDefinition(workflowId);

        for (int index = 0; index < taskJsons.size(); index++) {
            TaskJson taskJson = taskJsons.get(index);

            if (taskJson == null) {
                throw new IllegalArgumentException("Task JSON at index " + index + " in tasks list cannot be null");
            }

            String taskId = taskJson.id;

            if (taskId == null || taskId.isBlank()) {
                throw new IllegalArgumentException("Task JSON at index " + index + " in tasks list has a null or blank id");
            }

            TaskTypeJson taskTypeJson = taskJson.type;

            if (taskTypeJson == null) {
                throw new IllegalArgumentException("Type cannot be null for task '" + taskId + "'");
            }

            String taskTypeName = taskTypeJson.name;

            if (taskTypeName == null || taskTypeName.isBlank()) {
                throw new IllegalArgumentException("Type name cannot be null or blank for task '" + taskId + "'");
            }

            Integer taskTypeVersion = taskTypeJson.version;

            if (taskTypeVersion == null) {
                throw new IllegalArgumentException("Type version cannot be null for task '" + taskId + "'");
            }

            if (taskTypeVersion < 1) {
                throw new IllegalArgumentException("Type version cannot be less than 1 for task '" + taskId + "'");
            }

            TaskType taskType = new TaskType(taskTypeName, taskTypeVersion);

            RetryPolicyJson retryPolicyJson = taskJson.retryPolicy;
            RetryPolicy retryPolicy;

            if (retryPolicyJson != null) {
                RetryStrategy retryStrategy = parseRetryStrategy(retryPolicyJson.strategy);

                Integer maxAttempts = retryPolicyJson.maxAttempts;

                if (maxAttempts == null) {
                    throw new IllegalArgumentException("Retry policy max attempts cannot be null for task '" + taskId + "'");
                }

                if (maxAttempts < 1) {
                    throw new IllegalArgumentException("Retry policy max attempts cannot be less than 1 for task '" + taskId + "'");
                }

                Long initialDelayMs = retryPolicyJson.initialDelayMs;

                if (initialDelayMs == null) {
                    throw new IllegalArgumentException("Retry policy initial delay ms cannot be null for task '" + taskId + "'");
                }

                if (initialDelayMs < 0) {
                    throw new IllegalArgumentException("Retry policy initial delay ms cannot be less than 0 for task '" + taskId + "'");
                }

                retryPolicy = new RetryPolicy(retryStrategy, maxAttempts, initialDelayMs);
            } else {
                retryPolicy = RetryPolicy.none();
            }

            TaskConditionJson taskConditionJson = taskJson.condition;

            TaskCondition taskCondition;

            if (taskConditionJson == null) {
                taskCondition = null;
            } else {
                Object leftValue = taskConditionJson.left;

                if (leftValue == null) {
                    throw new IllegalStateException("Condition left value cannot be null for task '" + taskId + "'");
                }

                Object rightValue = taskConditionJson.right;

                if (rightValue == null) {
                    throw new IllegalStateException("Condition right value cannot be null for task '" + taskId + "'");
                }

                ConditionOperator conditionOperator = parseConditionOperator(taskConditionJson.operator);

                taskCondition = new TaskCondition(leftValue, conditionOperator, rightValue);
            }

            Boolean allowSkippedPredecessorsJson = taskJson.allowSkipped;

            boolean allowsSkippedPredecessors = allowSkippedPredecessorsJson == null ? false : allowSkippedPredecessorsJson;

            TaskDefinition taskDefinition = new TaskDefinition(taskJson.id, taskType, taskJson.config, retryPolicy, taskCondition, allowsSkippedPredecessors);

            workflowDefinition.addTask(taskDefinition);
        }

        List<DependencyJson> dependencyJsons = workflowJson.dependencies;

        if (dependencyJsons != null) {
            for (int index = 0; index < dependencyJsons.size(); index++) {
                DependencyJson dependencyJson = workflowJson.dependencies.get(index);

                if (dependencyJson == null) {
                    throw new IllegalArgumentException("Dependency JSON at index " + index + " in dependencies list cannot be null");
                }

                String prerequisiteTaskId = dependencyJson.from;

                if (prerequisiteTaskId == null) {
                    throw new IllegalArgumentException("Prerequisite task id at index " + index + " in dependencies list cannot be null");
                }

                String dependentTaskId = dependencyJson.to;

                if (dependentTaskId == null) {
                    throw new IllegalArgumentException("Dependent task id at index " + index + " in dependencies list cannot be null");
                }

                workflowDefinition.addDependency(prerequisiteTaskId, dependentTaskId);
            }
        }

        return workflowDefinition;
    }

    private RetryStrategy parseRetryStrategy(String strategyName) {
        if (strategyName == null || strategyName.isBlank()) {
            throw new IllegalStateException("Retry strategy name cannot be null or blank");
        }

        switch(strategyName) {
            case "none":
                return RetryStrategy.NONE;
            case "fixed-delay":
                return RetryStrategy.FIXED_DELAY;
            case "exponential-backoff":
                return RetryStrategy.EXPONENTIAL_BACKOFF;
            default:
                throw new IllegalArgumentException("Unknown retry strategy name: " + strategyName);
        }
    }

    private ConditionOperator parseConditionOperator(String conditionOperatorName) {
        if (conditionOperatorName == null || conditionOperatorName.isBlank()) {
            throw new IllegalStateException("Retry strategy name cannot be null or blank");
        }

        switch(conditionOperatorName) {
            case "equals", "=":
                return ConditionOperator.EQUALS;
            case "not-equals", "!=":
                return ConditionOperator.NOT_EQUALS;
            case "greater-than", ">":
                return ConditionOperator.GREATER_THAN;
            case "greater-than-or-equal", ">=":
                return ConditionOperator.GREATER_THAN_OR_EQUAL;
            case "less-than", "<":
                return ConditionOperator.LESS_THAN;
            case "less-than-or-equal", "<=":
                return ConditionOperator.LESS_THAN_OR_EQUAL;
            default:
                throw new IllegalArgumentException("Unknown condition operator name: " + conditionOperatorName);
        }
    }
}