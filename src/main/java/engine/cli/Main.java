package engine.cli;

import java.nio.file.Path;
import engine.compilation.*;
import engine.execution.*;
import engine.graph.TopologicalSorter;
import engine.resolution.TaskInputResolver;
import engine.io.WorkflowJsonLoader;
import engine.task.TaskRegistry;
import engine.task.tasks.DefaultTaskRegistryCreator;
import engine.workflow.WorkflowDefinition;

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

        DefaultTaskRegistryCreator defaultTaskRegistryCreator = new DefaultTaskRegistryCreator();
        TaskRegistry taskRegistry = defaultTaskRegistryCreator.createRegistry();

        TopologicalSorter sorter = new TopologicalSorter();

        ReferenceCollector referenceCollector = new ReferenceCollector();

        WorkflowCompiler workflowCompiler = new WorkflowCompiler(taskRegistry, sorter, referenceCollector);
        CompiledWorkflow compiledWorkflow = workflowCompiler.compile(workflowDefinition);

        TaskInputResolver taskInputResolver = new TaskInputResolver();

        TaskExecutor taskExecutor = new TaskExecutor(new ValueValidator());

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(taskRegistry, taskInputResolver, taskExecutor);
        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(compiledWorkflow);

        for (TaskExecutionResult taskExecutionResult : workflowExecutionResult.getTaskExecutionResults().values()) {
            System.out.println(taskExecutionResult.getTaskId() + " -> " + taskExecutionResult.getStatus());

            if (taskExecutionResult.getMessage() != null) {
                System.out.println("  message: " + taskExecutionResult.getMessage());
            }

            if (taskExecutionResult.getOutput() != null) {
                System.out.println("  output: " + taskExecutionResult.getOutput());
            }

            System.out.println("  attempts: " + taskExecutionResult.getAttemptCount());
        }

        WorkflowStatus workflowStatus = workflowExecutionResult.getWorkflowStatus();

        System.out.println("\nWorkflow Status: " + compiledWorkflow.getId() + " -> " + workflowStatus);

        if (workflowStatus == WorkflowStatus.FAILED || workflowStatus == WorkflowStatus.CANCELLED) {
            System.exit(1);
        }
    }

    private static void validateWorkflow(Path workflowPath) throws Exception {
        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = workflowJsonLoader.loadFromFile(workflowPath);

        DefaultTaskRegistryCreator defaultTaskRegistryCreator = new DefaultTaskRegistryCreator();
        TaskRegistry taskRegistry = defaultTaskRegistryCreator.createRegistry();

        TopologicalSorter sorter = new TopologicalSorter();

        ReferenceCollector referenceCollector = new ReferenceCollector();

        WorkflowCompiler workflowCompiler = new WorkflowCompiler(taskRegistry, sorter, referenceCollector);
        workflowCompiler.compile(workflowDefinition);
    }
}