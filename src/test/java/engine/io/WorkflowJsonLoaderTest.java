package engine.io;

import engine.policy.RetryStrategy;
import engine.workflowDefinition.TaskDefinition;
import engine.workflowDefinition.WorkflowDefinition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorkflowJsonLoaderTest {

    @Test
    void loadsWorkflowFromJsonString() throws Exception {
        String json = """
                {
                  "id": "workflowDefinition-1",
                  "tasks": [
                    {
                      "id": "task-1",
                      "type": "print.message",
                      "config": {
                        "message": "test"
                      }
                    },
                    {
                      "id": "task-2",
                      "type": "print.message",
                      "config": {
                        "message": "test"
                      }
                    }
                  ],
                  "dependencies": [
                    {
                      "from": "start",
                      "to": "end"
                    }
                  ]
                }
                """;

        WorkflowJsonLoader loader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = loader.loadFromJson(json);

        assertEquals("workflowDefinition-1", workflowDefinition.getId());
        assertEquals(2, workflowDefinition.getTaskDefinitions().size());
        assertEquals(1, workflowDefinition.getDependencies().size());
    }

    @Test
    void missingRetryPolicyDefaultsToNone() throws Exception {
        String json = """
                {
                  "id": "workflowDefinition-1",
                  "tasks": [
                    {
                      "id": "task-1",
                      "type": "print.message",
                      "config": {
                        "message": "test"
                      }
                    }
                  ],
                  "dependencies": []
                }
                """;

        WorkflowJsonLoader loader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = loader.loadFromJson(json);

        TaskDefinition task = workflowDefinition.getTaskDefinitions().get("task-1");

        assertEquals(RetryStrategy.NONE, task.getRetryPolicy().getStrategy());
    }

    @Test
    void loadsFixedDelayRetryPolicy() throws Exception {
        String json = """
                {
                  "id": "workflowDefinition-1",
                  "tasks": [
                    {
                      "id": "task-1",
                      "type": "print.message",
                      "retryPolicy": {
                        "strategy": "fixed-delay",
                        "maxAttempts": 3,
                        "initialDelayMs": 1000
                      },
                      "config": {
                        "message": "test"
                      }
                    }
                  ],
                  "dependencies": []
                }
                """;

        WorkflowJsonLoader loader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = loader.loadFromJson(json);

        TaskDefinition task = workflowDefinition.getTaskDefinitions().get("task-1");

        assertEquals(RetryStrategy.FIXED_DELAY, task.getRetryPolicy().getStrategy());
        assertEquals(3, task.getRetryPolicy().getMaxAttempts());
        assertEquals(1000, task.getRetryPolicy().getInitialDelayMs());
    }

    @Test
    void throwsWhenRetryStrategyIsUnknown() {
        String json = """
                {
                  "id": "workflowDefinition-1",
                  "tasks": [
                    {
                      "id": "task-1",
                      "type": "print.message",
                      "retryPolicy": {
                        "strategy": "unknown",
                        "maxAttempts": 3,
                        "initialDelayMs": 1000
                      },
                      "config": {
                        "message": "test"
                      }
                    }
                  ],
                  "dependencies": []
                }
                """;

        WorkflowJsonLoader loader = new WorkflowJsonLoader();

        assertThrows(IllegalArgumentException.class, () -> loader.loadFromJson(json));
    }

    @Test
    void throwsWhenWorkflowIdIsMissing() {
        String json = """
                {
                  "tasks": [],
                  "dependencies": []
                }
                """;

        WorkflowJsonLoader loader = new WorkflowJsonLoader();

        assertThrows(IllegalArgumentException.class, () -> loader.loadFromJson(json));
    }
}