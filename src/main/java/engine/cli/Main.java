package engine.cli;

import java.nio.file.Path;
import engine.compilation.ExecutionPlan;
import engine.compilation.WorkflowCompiler;
import engine.execution.*;
import engine.graph.TopologicalSorter;
import engine.io.WorkflowJsonLoader;
import engine.task.TaskRegistry;
import engine.task.tasks.DefaultTasks;
import engine.validation.WorkflowValidator;
import engine.workflow.Workflow;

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

        Workflow workflow = workflowJsonLoader.loadFromFile(workflowPath);

        TaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        ExecutionPlan plan = compiler.createPlan(workflow);

        TaskExecutor taskExecutor = new TaskExecutor();

        WorkflowExecutor workflowExecutor = new WorkflowExecutor(registry, taskExecutor);

        workflowExecutor.execute(plan);
    }

    private static void validateWorkflow(Path workflowPath) throws Exception {
        WorkflowJsonLoader workflowJsonLoader = new WorkflowJsonLoader();

        Workflow workflow = workflowJsonLoader.loadFromFile(workflowPath);
        TaskRegistry registry = DefaultTasks.buildDefaultRegistry();

        WorkflowValidator validator = new WorkflowValidator(registry);

        TopologicalSorter sorter = new TopologicalSorter();

        WorkflowCompiler compiler = new WorkflowCompiler(validator, sorter);

        compiler.createPlan(workflow);
    }
}