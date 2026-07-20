package engine.integration;

import java.nio.file.Files;
import java.nio.file.Path;

import engine.compilation.OldCompiledWorkflow;
import engine.compilation.OldWorkflowCompiler;
import engine.execution.*;
import engine.workflow.WorkflowDefinition;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

import engine.graph.TopologicalSorter;
import engine.resolution.TaskOutputConverter;
import engine.io.WorkflowJsonLoader;
import engine.task.OldTaskRegistry;
import engine.task.tasks.DefaultTasks;
import engine.validation.WorkflowValidator;

class WorkflowIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void workflowCanUsePreviousTaskOutputInLaterTaskConfig() throws Exception {
        Path filePath = tempDir.resolve("result.txt");

        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = workflowJsonLoader.loadFromJson(String.format(
                """
                {
                    "id": "template-workflowDefinition",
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

        OldTaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(new WorkflowValidator(registry), new TopologicalSorter());
        OldCompiledWorkflow plan = compiler.createPlan(workflowDefinition);

        OldWorkflowExecutor executor = new OldWorkflowExecutor(registry, new OldTaskExecutor(), new TaskOutputConverter());
        WorkflowExecutionResult result = executor.execute(plan);

        assertEquals(WorkflowStatus.SUCCESS, result.getStatus());
        assertTrue(Files.exists(filePath));
        assertEquals("printed message", Files.readString(filePath));
    }
}