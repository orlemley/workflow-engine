package engine;

import engine.compilation.ReferenceCollector;
import engine.compilation.TaskConditionCompiler;
import engine.compilation.ValueCompiler;
import engine.compilation.WorkflowCompiler;
import engine.execution.*;
import engine.graph.TopologicalSorter;
import engine.policy.FixedDurationTaskLeasePolicy;
import engine.policy.RetryDelayCalculator;
import engine.policy.TaskLeasePolicy;
import engine.resolution.TaskInputResolver;
import engine.resolution.TaskOutputProvider;
import engine.state.ExecutionStateManager;
import engine.task.TaskRegistry;
import engine.task.TaskRegistryBuilder;
import engine.task.tasks.DefaultTaskRegistryCreator;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class WorkflowEngineBuilder {
    private ExecutionStateManager stateManager;

    public WorkflowEngine buildWorkflowEngine() {
        if (stateManager == null) {
            throw new IllegalStateException("Workflow engine builder cannot build a workflow engine without an execution state manager. Use .with(stateManager) to add one");
        }

        TaskRegistryBuilder taskRegistryBuilder = new TaskRegistryBuilder();
        new DefaultTaskRegistryCreator().registerInto(taskRegistryBuilder);
        TaskRegistry taskRegistry = taskRegistryBuilder.buildTaskRegistry();

        WorkflowCompiler workflowCompiler = new WorkflowCompiler(taskRegistry, new TopologicalSorter(), new ReferenceCollector(), new TaskConditionCompiler(new ValueCompiler()));

        Clock clock = Clock.systemUTC();

        String schedulerId = UUID.randomUUID().toString();

        TaskLeasePolicy attemptLeasePolicy = new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20));
        TaskLeasePolicy successorProcessingLeasePolicy = new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20));

        ScheduledExecutorService scheduledExecutor = Executors.newSingleThreadScheduledExecutor();

        WorkflowWakeUpService workflowWakeUpService = new WorkflowWakeUpService(scheduledExecutor, clock);
        AttemptHeartbeatService attemptHeartbeatService = new AttemptHeartbeatService(stateManager, scheduledExecutor, workflowWakeUpService, Duration.ofSeconds(20), Duration.ofSeconds(15));

        TaskInputResolver taskInputResolver = new TaskInputResolver(new TaskOutputProvider(stateManager));

        ValueValidator valueValidator = new ValueValidator();

        TaskExecutor taskExecutor = new TaskExecutor(valueValidator);

        TaskWorker taskWorker = new TaskWorker(stateManager, workflowWakeUpService, attemptHeartbeatService, taskInputResolver, valueValidator, taskExecutor, taskRegistry, new RetryDelayCalculator(), clock);

        int maxWorkers = 4;

        ExecutorService taskDispatcherExecutor = Executors.newFixedThreadPool(maxWorkers);
        TaskDispatcher taskDispatcher = new TaskDispatcher(taskDispatcherExecutor, taskWorker, maxWorkers);

        TaskScheduler taskScheduler = new TaskScheduler(clock, schedulerId, attemptLeasePolicy, successorProcessingLeasePolicy, new RetryDelayCalculator(), new ConditionEvaluator(), taskInputResolver, stateManager, workflowWakeUpService, taskDispatcher);

        ExecutorService advanceDispatcherExecutor = Executors.newFixedThreadPool(4);
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = new WorkflowAdvanceDispatcher(advanceDispatcherExecutor, taskScheduler);

        workflowWakeUpService.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);
        taskDispatcher.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);

        WorkflowEngineCloseables closeables = new WorkflowEngineCloseables(workflowAdvanceDispatcher, taskDispatcher, scheduledExecutor);

        return new WorkflowEngine(workflowCompiler, stateManager, workflowAdvanceDispatcher, closeables);
    }

    public WorkflowEngineBuilder withExecutionStateManager(ExecutionStateManager stateManager) {
        if (this.stateManager != null) {
            throw new IllegalStateException("Cannot make workflow engine builder with execution state manager because it already has an execution state manager");
        }

        this.stateManager = stateManager;

        return this;
    }
}