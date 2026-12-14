package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.engine.policy.RetryPolicy;
import workflow.engine.policy.RetryStrategy;
import workflow.engine.task.ConditionOperator;
import workflow.engine.task.TaskCondition;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;
import workflow.engine.workflow.TaskDefinition;
import workflow.engine.workflow.WorkflowDefinition;
import workflow.web.dto.DependencyDto;
import workflow.web.dto.workflow.*;
import workflow.web.persistence.workflow.UserWorkflowRoles;

import java.util.ArrayList;
import java.util.List;

@Component
public class WorkflowDefinitionMapper {
    public WorkflowDefinitionDto convertToDto(WorkflowDefinition workflowDefinition) {
        if (workflowDefinition == null) {
            throw new IllegalArgumentException("Workflow definition cannot be null");
        }

        List<TaskDefinitionDto> taskDefinitionDtos = new ArrayList<>();

        for (TaskDefinition taskDefinition : workflowDefinition.getTaskDefinitions().values()) {
            TaskType taskType = taskDefinition.getType();

            TaskTypeDto taskTypeDto = new TaskTypeDto(taskType.getName(), taskType.getVersion());

            RetryPolicy retryPolicy = taskDefinition.getRetryPolicy();

            RetryPolicyDto retryPolicyDto = new RetryPolicyDto(
                    convertRetryStrategyToString(retryPolicy.getStrategy()),
                    retryPolicy.getMaxAttempts(),
                    retryPolicy.getInitialDelayMs()
            );

            TaskCondition taskCondition = taskDefinition.getTaskCondition();
            TaskConditionDto taskConditionDto;

            if (taskCondition == null) {
                taskConditionDto = null;
            } else {
                taskConditionDto = new TaskConditionDto(
                        taskCondition.getLeftValue(),
                        convertConditionOperatorToString(taskCondition.getConditionOperator()),
                        taskCondition.getRightValue()
                );
            }

            TaskDefinitionDto taskDefinitionDto = new TaskDefinitionDto(
                    taskDefinition.getId(),
                    taskTypeDto,
                    taskDefinition.getConfig(),
                    retryPolicyDto,
                    taskConditionDto,
                    taskDefinition.allowsSkippedPredecessors()
            );

            taskDefinitionDtos.add(taskDefinitionDto);
        }

        List<DependencyDto> dependencyDtos = new ArrayList<>();

        for (Dependency dependency : workflowDefinition.getDependencies()) {
            DependencyDto dependencyDto = new DependencyDto(
                    dependency.getPrerequisiteTaskId(),
                    dependency.getDependentTaskId()
            );

            dependencyDtos.add(dependencyDto);
        }

        return new WorkflowDefinitionDto(taskDefinitionDtos, dependencyDtos);
    }

    public WorkflowDefinition convertToWorkflowDefinition(WorkflowDefinitionDto workflowDefinitionDto, String workflowId) {
        if (workflowDefinitionDto == null) {
            throw new IllegalArgumentException("Workflow definition DTO cannot be null");
        }

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        List<TaskDefinitionDto> taskDefinitionDtos = workflowDefinitionDto.taskDefinitionDtos;

        if (taskDefinitionDtos == null) {
            throw new IllegalArgumentException("Workflow tasks cannot be null");
        }

        WorkflowDefinition workflowDefinition = new WorkflowDefinition(workflowId);

        for (int index = 0; index < taskDefinitionDtos.size(); index++) {
            TaskDefinitionDto taskDefinitionDto = taskDefinitionDtos.get(index);

            if (taskDefinitionDto == null) {
                throw new IllegalArgumentException("Task definition DTO at index " + index + " in tasks list cannot be null");
            }

            String taskId = taskDefinitionDto.id;

            if (taskId == null || taskId.isBlank()) {
                throw new IllegalArgumentException("Task definition DTO at index " + index + " in tasks list has a null or blank id");
            }

            TaskTypeDto taskTypeDto = taskDefinitionDto.type;

            if (taskTypeDto == null) {
                throw new IllegalArgumentException("Type cannot be null for task '" + taskId + "'");
            }

            String taskTypeName = taskTypeDto.name;

            if (taskTypeName == null || taskTypeName.isBlank()) {
                throw new IllegalArgumentException("Type name cannot be null or blank for task '" + taskId + "'");
            }

            Integer taskTypeVersion = taskTypeDto.version;

            if (taskTypeVersion == null) {
                throw new IllegalArgumentException("Type version cannot be null for task '" + taskId + "'");
            }

            if (taskTypeVersion < 1) {
                throw new IllegalArgumentException("Type version cannot be less than 1 for task '" + taskId + "'");
            }

            TaskType taskType = new TaskType(taskTypeName, taskTypeVersion);

            RetryPolicyDto retryPolicyDto = taskDefinitionDto.retryPolicy;
            RetryPolicy retryPolicy;

            if (retryPolicyDto != null) {
                RetryStrategy retryStrategy = parseRetryStrategy(retryPolicyDto.strategy);

                Integer maxAttempts = retryPolicyDto.maxAttempts;

                if (maxAttempts == null) {
                    throw new IllegalArgumentException("Retry policy max attempts cannot be null for task '" + taskId + "'");
                }

                if (maxAttempts < 1) {
                    throw new IllegalArgumentException("Retry policy max attempts cannot be less than 1 for task '" + taskId + "'");
                }

                Long initialDelayMs = retryPolicyDto.initialDelayMs;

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

            TaskConditionDto taskConditionDto = taskDefinitionDto.condition;
            TaskCondition taskCondition;

            if (taskConditionDto == null) {
                taskCondition = null;
            } else {
                Object leftValue = taskConditionDto.left;

                if (leftValue == null) {
                    throw new IllegalStateException("Condition left value cannot be null for task '" + taskId + "'");
                }

                Object rightValue = taskConditionDto.right;

                if (rightValue == null) {
                    throw new IllegalStateException("Condition right value cannot be null for task '" + taskId + "'");
                }

                ConditionOperator conditionOperator = parseConditionOperator(taskConditionDto.operator);

                taskCondition = new TaskCondition(leftValue, conditionOperator, rightValue);
            }

            TaskDefinition taskDefinition = new TaskDefinition(
                    taskId,
                    taskType,
                    taskDefinitionDto.config,
                    retryPolicy,
                    taskCondition,
                    taskDefinitionDto.allowSkipped
            );

            workflowDefinition.addTask(taskDefinition);
        }

        List<DependencyDto> dependencyDtos = workflowDefinitionDto.dependencyDtos;

        if (dependencyDtos != null) {
            for (int index = 0; index < dependencyDtos.size(); index++) {
                DependencyDto dependencyDto = dependencyDtos.get(index);

                if (dependencyDto == null) {
                    throw new IllegalArgumentException("Dependency DTO at index " + index + " in dependencies list cannot be null");
                }

                String prerequisiteTaskId = dependencyDto.from;

                if (prerequisiteTaskId == null) {
                    throw new IllegalArgumentException("Prerequisite task id at index " + index + " in dependencies list cannot be null");
                }

                String dependentTaskId = dependencyDto.to;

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

    private String convertRetryStrategyToString(RetryStrategy retryStrategy) {
        switch(retryStrategy) {
            case NONE:
                return "none";
            case FIXED_DELAY:
                return "fixed-delay";
            case EXPONENTIAL_BACKOFF:
                return "exponential-backoff";
            default:
                throw new IllegalArgumentException("Unknown retry strategy: " + retryStrategy);
        }
    }

    private ConditionOperator parseConditionOperator(String conditionOperatorName) {
        if (conditionOperatorName == null || conditionOperatorName.isBlank()) {
            throw new IllegalStateException("Condition operator name cannot be null or blank");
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

    private String convertConditionOperatorToString(ConditionOperator conditionOperator) {
        switch(conditionOperator) {
            case EQUALS:
                return "equals";
            case NOT_EQUALS:
                return "not-equals";
            case GREATER_THAN:
                return "greater-than";
            case GREATER_THAN_OR_EQUAL:
                return "greater-than-or-equal";
            case LESS_THAN:
                return "less-than";
            case LESS_THAN_OR_EQUAL:
                return "less-than-or-equal";
            default:
                throw new IllegalArgumentException("Unknown condition operator: " + conditionOperator);
        }
    }

    public UserWorkflowRolesResponse convertToUserWorkflowRolesResponse(UserWorkflowRoles userWorkflowRoles) {
        return new UserWorkflowRolesResponse(
                userWorkflowRoles.getUserId(),
                userWorkflowRoles.getUserName(),
                userWorkflowRoles.getWorkflowRoles()
        );
    }
}