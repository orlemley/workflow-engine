package engine.cli;

import java.nio.file.Path;
import engine.compilation.OldCompiledWorkflow;
import engine.compilation.OldWorkflowCompiler;
import engine.execution.*;
import engine.graph.TopologicalSorter;
import engine.interpolation.TaskOutputConverter;
import engine.io.WorkflowJsonLoader;
import engine.task.OldTaskRegistry;
import engine.task.tasks.DefaultTasks;
import engine.validation.WorkflowValidator;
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

        OldTaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(validator, sorter);

        OldCompiledWorkflow plan = compiler.createPlan(workflowDefinition);

        TaskExecutor taskExecutor = new TaskExecutor();

        TaskOutputConverter taskOutputConverter = new TaskOutputConverter();

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, taskExecutor, taskOutputConverter);

        WorkflowExecutionResult workflowExecutionResult = workflowExecutor.execute(plan);

        for (TaskExecutionResult taskExecutionResult : workflowExecutionResult.getTaskResults()) {
            System.out.println(taskExecutionResult.getTaskId() + " -> " + taskExecutionResult.getStatus());

            if (taskExecutionResult.getMessage() != null) {
                System.out.println("  error message: " + taskExecutionResult.getMessage());
            }

            if (taskExecutionResult.getOutput() != null) {
                System.out.println("  output: " + taskExecutionResult.getOutput());
            }
        }
    }

    private static void validateWorkflow(Path workflowPath) throws Exception {
        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        WorkflowDefinition workflowDefinition = workflowJsonLoader.loadFromFile(workflowPath);
        OldTaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        OldWorkflowCompiler compiler = new OldWorkflowCompiler(validator, sorter);

        compiler.createPlan(workflowDefinition);
    }
}