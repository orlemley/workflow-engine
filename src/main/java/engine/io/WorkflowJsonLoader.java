package engine.io;

import java.util.List;
import java.io.IOException;
import java.nio.file.Path;
import com.fasterxml.jackson.databind.ObjectMapper;
import engine.policy.RetryPolicy;
import engine.policy.RetryStrategy;
import engine.workflow.Workflow;
import engine.workflow.TaskDefinition;

public class WorkflowJsonLoader {
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Workflow loadFromFile(Path path) throws IOException {
        WorkflowJson workflowJson = objectMapper.readValue(path.toFile(), WorkflowJson.class);

        return toWorkflow(workflowJson);
    }

    public Workflow loadFromJson(String json) throws IOException {
        WorkflowJson workflowJson = objectMapper.readValue(json, WorkflowJson.class);

        return toWorkflow(workflowJson);
    }

    private Workflow toWorkflow(WorkflowJson workflowJson) {
        String workflowId = workflowJson.id;

        if (workflowId == null || workflowId.isBlank()) {
            throw new IllegalArgumentException("Workflow id cannot be null or blank");
        }

        List<TaskJson> taskJsons = workflowJson.tasks;

        if (taskJsons == null) {
            throw new IllegalArgumentException("Workflow tasks cannot be null");
        }

        Workflow workflow = new Workflow(workflowId);

        for (TaskJson taskJson : taskJsons) {
            RetryPolicyJson retryPolicyJson = taskJson.retryPolicy;

            RetryPolicy retryPolicy;

            if (retryPolicyJson != null) {
                RetryStrategy retryStrategy = parseRetryStrategy(retryPolicyJson.strategy);

                retryPolicy = new RetryPolicy(retryStrategy, retryPolicyJson.maxAttempts, retryPolicyJson.initialDelayMs);
            } else {
                retryPolicy = RetryPolicy.none();
            }

            TaskDefinition taskDefinition = new TaskDefinition(taskJson.id, taskJson.type, taskJson.config, retryPolicy);

            workflow.addTask(taskDefinition);
        }

        List<DependencyJson> dependencyJsons = workflowJson.dependencies;

        if (dependencyJsons != null) {
            for (DependencyJson dependencyJson : dependencyJsons) {
                workflow.addDependency(dependencyJson.from, dependencyJson.to);
            }
        }

        return workflow;
    }

    private RetryStrategy parseRetryStrategy(String strategyName) {
        if (strategyName == null || strategyName.isBlank()) {
            throw new IllegalArgumentException("Retry strategy name cannot be null or blank");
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
}