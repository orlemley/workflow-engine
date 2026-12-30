package workflow.engine;

import workflow.engine.compilation.ReferenceCollector;
import workflow.engine.compilation.TaskConditionCompiler;
import workflow.engine.compilation.ValueCompiler;
import workflow.engine.compilation.WorkflowCompiler;
import workflow.engine.execution.*;
import workflow.engine.graph.TopologicalSorter;
import workflow.engine.policy.FixedDurationTaskLeasePolicy;
import workflow.engine.policy.RetryDelayCalculator;
import workflow.engine.policy.TaskLeasePolicy;
import workflow.engine.resolution.TaskInputResolver;
import workflow.engine.resolution.TaskOutputProvider;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.task.TaskRegistry;
import workflow.engine.task.TaskRegistryBuilder;
import workflow.engine.task.tasks.DefaultTaskRegistryCreator;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

public class WorkflowEngineBuilder {
    private ExecutionStateManager stateManager;
    private TaskRegistry taskRegistry;

    public WorkflowEngine buildWorkflowEngine() {
        if (stateManager == null) {
            throw new IllegalStateException("Workflow engine builder cannot build a workflow engine without an execution state manager. Use .with(stateManager) to add one");
        }

        TaskRegistry resolvedTaskRegistry = taskRegistry != null ? taskRegistry : new DefaultTaskRegistryCreator().createRegistry();

        WorkflowCompiler workflowCompiler = new WorkflowCompiler(resolvedTaskRegistry, new TopologicalSorter(), new ReferenceCollector(), new TaskConditionCompiler(new ValueCompiler()));

        Clock clock = Clock.systemUTC();

        String schedulerId = UUID.randomUUID().toString();

        TaskLeasePolicy attemptLeasePolicy = new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20), 5);
        TaskLeasePolicy successorProcessingLeasePolicy = new FixedDurationTaskLeasePolicy(Duration.ofSeconds(60), Duration.ofSeconds(20));

        ScheduledExecutorService scheduledExecutor = Executors.newSingleThreadScheduledExecutor();

        WorkflowWakeUpService workflowWakeUpService = new WorkflowWakeUpService(scheduledExecutor, clock);
        AttemptHeartbeatService attemptHeartbeatService = new AttemptHeartbeatService(stateManager, scheduledExecutor, workflowWakeUpService, Duration.ofSeconds(20), Duration.ofSeconds(15));

        TaskInputResolver taskInputResolver = new TaskInputResolver(new TaskOutputProvider(stateManager));

        ValueValidator valueValidator = new ValueValidator();

        TaskExecutor taskExecutor = new TaskExecutor(valueValidator);

        TaskWorker taskWorker = new TaskWorker(stateManager, workflowWakeUpService, attemptHeartbeatService, taskInputResolver, valueValidator, taskExecutor, resolvedTaskRegistry, new RetryDelayCalculator(), clock);

        int maxWorkers = 4;

        ExecutorService taskDispatcherExecutor = Executors.newFixedThreadPool(maxWorkers);
        TaskDispatcher taskDispatcher = new TaskDispatcher(taskDispatcherExecutor, taskWorker, maxWorkers);

        Duration schedulerLeaseDuration = Duration.ofMinutes(3);

        TaskScheduler taskScheduler = new TaskScheduler(clock, schedulerId, attemptLeasePolicy, successorProcessingLeasePolicy, new ConditionEvaluator(), taskInputResolver, stateManager, workflowWakeUpService, taskDispatcher);

        ExecutorService advanceDispatcherExecutor = Executors.newFixedThreadPool(4);
        WorkflowAdvanceDispatcher workflowAdvanceDispatcher = new WorkflowAdvanceDispatcher(advanceDispatcherExecutor, taskScheduler, taskDispatcher);

        workflowWakeUpService.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);
        taskDispatcher.setWorkflowAdvanceDispatcher(workflowAdvanceDispatcher);

        ScheduledExecutorService reconciliationExecutorService = Executors.newSingleThreadScheduledExecutor();

        WorkflowReconciliationService workflowReconciliationService = new WorkflowReconciliationService(schedulerId, schedulerLeaseDuration, stateManager, workflowAdvanceDispatcher, workflowWakeUpService, reconciliationExecutorService);

        WorkflowEngineCloseables closeables = new WorkflowEngineCloseables(workflowAdvanceDispatcher, taskDispatcher, scheduledExecutor, workflowReconciliationService);

        return new WorkflowEngine(workflowCompiler, stateManager, workflowAdvanceDispatcher, workflowWakeUpService, workflowReconciliationService, closeables, clock, schedulerId, schedulerLeaseDuration);
    }

    public WorkflowEngineBuilder withExecutionStateManager(ExecutionStateManager stateManager) {
        if (this.stateManager != null) {
            throw new IllegalStateException("Cannot make workflow engine builder with execution state manager because it already has an execution state manager");
        }

        this.stateManager = stateManager;

        return this;
    }

    public WorkflowEngineBuilder withTaskRegistry(TaskRegistry taskRegistry) {
        if (this.taskRegistry != null) {
            throw new IllegalStateException("Cannot make workflow engine builder with task registry because it already has a task registryr");
        }

        this.taskRegistry = taskRegistry;

        return this;
    }
}