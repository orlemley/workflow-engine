package workflow.engine.cli;

import java.nio.file.Path;
import java.time.Clock;
import java.util.Map;

import workflow.engine.WorkflowEngine;
import workflow.engine.WorkflowEngineBuilder;
import workflow.engine.hash.CompiledWorkflowHasher;
import workflow.engine.io.WorkflowJsonLoader;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.engine.state.memory.InMemoryExecutionStateManager;
import workflow.engine.workflow.WorkflowDefinition;

public class Main {
    public static void main(String[] args) {
        for (int i = 0; i < args.length; i++) {
            if ((i + 1) >= args.length) {
                System.out.println("Missing argument after flag " + args[i]);
                System.exit(1);
            }

            try {
                switch(args[i]) {
                    case "--run":
                        runWorkflow(Path.of(args[++i]));
                        break;
                    case "--validate":
                        validateWorkflow(Path.of(args[++i]));
                        System.out.println("Workflow at " + args[i] + " is valid");
                        break;
                    default:
                        System.out.println("Unknown argument type: " + args[i]);
                        System.exit(1);
                }
            } catch (Exception exception){
                System.out.println("Error: " + exception.getMessage() + " at argument " + args[i]);
                System.exit(1);
            }
        }
    }

    private static void runWorkflow(Path workflowPath) throws Exception {
        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = workflowJsonLoader.loadFromFile(workflowPath);

        WorkflowEngineBuilder workflowEngineBuilder = new WorkflowEngineBuilder().withExecutionStateManager(
                new InMemoryExecutionStateManager(
                        Clock.systemUTC(),
                        new CompiledWorkflowHasher()
                )
        );

        try (WorkflowEngine workflowEngine = workflowEngineBuilder.buildWorkflowEngine()) {
            String workflowRunId = workflowEngine.submitWorkflow(workflowDefinition);

            WorkflowRunSnapshot completedWorkflowRun = workflowEngine.awaitWorkflowCompletion(workflowRunId);

            Map<String, TaskRunSnapshot> taskRuns = workflowEngine.getTaskRuns(workflowRunId);

            String workflowId = workflowDefinition.getId();

            System.out.println("Workflow: " + workflowId);
            System.out.println("Workflow run: " + workflowRunId);

            for (Map.Entry<String, TaskRunSnapshot> entry : taskRuns.entrySet()) {
                String taskId = entry.getKey();
                TaskRunSnapshot taskRun = entry.getValue();

                System.out.println(taskId + " -> " + taskRun.getTaskRunStatus());
                System.out.println(taskRun.getOutput());
            }

            System.out.println("Workflow - " + workflowId + " -> " + completedWorkflowRun.getWorkflowRunStatus());
        }
    }

    private static void validateWorkflow(Path workflowPath) throws Exception {
        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = workflowJsonLoader.loadFromFile(workflowPath);

        WorkflowEngineBuilder workflowEngineBuilder = new WorkflowEngineBuilder().withExecutionStateManager(
                new InMemoryExecutionStateManager(
                        Clock.systemUTC(),
                        new CompiledWorkflowHasher()
                )
        );

        try (WorkflowEngine workflowEngine = workflowEngineBuilder.buildWorkflowEngine()) {
            workflowEngine.compile(workflowDefinition);

            System.out.println("Workflow '" + workflowDefinition.getId() + "' was able to be successfully compiled");
        }
    }
}