package engine.integration;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import engine.compilation.ExecutionPlan;
import engine.compilation.WorkflowCompiler;
import engine.execution.TaskExecutor;
import engine.execution.WorkflowExecutor;
import engine.execution.WorkflowExecutionResult;
import engine.execution.WorkflowStatus;
import engine.graph.TopologicalSorter;
import engine.interpolation.TaskOutputConverter;
import engine.io.WorkflowJsonLoader;
import engine.task.TaskRegistry;
import engine.task.tasks.DefaultTasks;
import engine.validation.WorkflowValidator;
import engine.workflow.Workflow;

class WorkflowIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void workflowCanUsePreviousTaskOutputInLaterTaskConfig() throws Exception {
        Path filePath = tempDir.resolve("result.txt");

        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        Workflow workflow = workflowJsonLoader.loadFromJson(String.format(
                """
                {
                    "id": "template-workflow",
                    "tasks": [
                        {
                            "id": "task-1",
                            "type": "print.message",
                            "config": {
                            "message": "printed message"
                            },
                            "retryPolicy": {
                                "strategy": "fixed-delay",
                                "maxAttempts": 3,
                                "initialDelayMs": 1000
                            }
                        },
                        {
                            "id": "task-2",
                            "type": "file.write",
                            "config": {
                                "path": "%s",
                                "text": "{{task-1.output}}",
                                "mode": "write"
                            },
                            "retryPolicy": {
                                "strategy": "exponential-backoff",
                                "maxAttempts": 3,
                                "initialDelayMs": 1000
                            }
                        }
                    ],
                    "dependencies": [
                        {
                            "from": "task-1",
                            "to": "task-2"
                        }
                    ]
                }
                """,
                filePath.toString().replace("\\", "/")
        ));

        TaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        WorkflowCompiler compiler = new WorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());
        ExecutionPlan plan = compiler.createPlan(workflow);

        WorkflowExecutor executor = new WorkflowExecutor(registry, new TaskExecutor(), new TaskOutputConverter());
        WorkflowExecutionResult result = executor.execute(plan);

        assertEquals(WorkflowStatus.SUCCESS, result.getStatus());
        assertTrue(Files.exists(filePath));
        assertEquals("printed message", Files.readString(filePath));
    }
}