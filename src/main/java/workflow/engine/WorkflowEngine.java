package workflow.engine;

import java.time.Clock;
import java.time.Instant;
import java.util.*;

import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.WorkflowCompiler;
import workflow.engine.execution.WorkflowAdvanceDispatcher;
import workflow.engine.execution.WorkflowWakeUpService;
import workflow.engine.state.*;
import workflow.engine.workflow.WorkflowDefinition;

public class WorkflowEngine implements AutoCloseable {
    private final WorkflowCompiler workflowCompiler;
    private final ExecutionStateManager stateManager;
    private final WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final WorkflowWakeUpService workflowWakeUpService;
    private final WorkflowEngineCloseables closeables;
    private final Clock clock;

    public WorkflowEngine(WorkflowCompiler workflowCompiler, ExecutionStateManager stateManager, WorkflowAdvanceDispatcher workflowAdvanceDispatcher, WorkflowWakeUpService workflowWakeUpService, WorkflowEngineCloseables closeables, Clock clock) {
        if (workflowCompiler == null) {
            throw new IllegalArgumentException("Workflow compiler cannot be null");
        }

        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        if (workflowWakeUpService == null) {
            throw new IllegalArgumentException("Workflow wake up service cannot be null");
        }

        if (closeables == null) {
            throw new IllegalArgumentException("Workflow engine closeables cannot be null");
        }

        if (clock == null) {
            throw new IllegalArgumentException("Clock cannot be null");
        }

        this.workflowCompiler = workflowCompiler;
        this.stateManager = stateManager;
        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
        this.workflowWakeUpService = workflowWakeUpService;
        this.closeables = closeables;
        this.clock = clock;
    }

    public CompiledWorkflowSnapshot compileAndStoreWorkflow(WorkflowDefinition workflowDefinition, String workflowName) {
        CompiledWorkflow compiledWorkflow = compile(workflowDefinition);

        return stateManager.storeCompiledWorkflow(workflowDefinition.getId(), workflowName, compiledWorkflow);
    }

    public CompiledWorkflow compile(WorkflowDefinition workflowDefinition) {
        return workflowCompiler.compile(workflowDefinition);
    }

    public String submitWorkflow(WorkflowDefinition workflowDefinition) {
        return submitCompiledWorkflow(workflowCompiler.compile(workflowDefinition));
    }

    public String submitCompiledWorkflow(CompiledWorkflow compiledWorkflow) {
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = stateManager.storeCompiledWorkflow(compiledWorkflow.getId(), null, compiledWorkflow);

        return submitStoredCompiledWorkflow(compiledWorkflowSnapshot.getCompiledWorkflowId());
    }

    public WorkflowRunOperationResult startStoredCompiledWorkflow(String compiledWorkflowId) {
        String workflowRunId = submitStoredCompiledWorkflow(compiledWorkflowId);

        WorkflowRunSnapshot workflowRunSnapshot = getRun(workflowRunId);
        Map<String, TaskRunSnapshot> taskRunSnapshots = getTaskRuns(workflowRunId);

        return new WorkflowRunOperationResult(workflowRunSnapshot, taskRunSnapshots);
    }

    public String submitStoredCompiledWorkflow(String compiledWorkflowId) {
        String workflowRunId = UUID.randomUUID().toString();

        Optional<WorkflowRunSnapshot> optionalCreatedWorkflowRun = stateManager.tryCreateWorkflowRun(workflowRunId, compiledWorkflowId);

        if (optionalCreatedWorkflowRun.isEmpty()) {
            throw new IllegalStateException("Failed to create workflow run");
        }

        workflowAdvanceDispatcher.requestAdvance(workflowRunId);

        return workflowRunId;
    }

    public CompiledWorkflowSnapshot getCompiledWorkflow(String compiledWorkflowId) {
        return stateManager.getCompiledWorkflow(compiledWorkflowId);
    }

    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflows() {
        return stateManager.getCompiledWorkflows();
    }

    public Map<String, CompiledWorkflowSnapshot> getCompiledWorkflowsByWorkflowIds(Set<String> workflowIds) {
        return stateManager.getCompiledWorkflowsByWorkflowIds(workflowIds);
    }

    public CompiledWorkflowSummary getCompiledWorkflowSummary(String compiledWorkflowId) {
        return stateManager.getCompiledWorkflowSummary(compiledWorkflowId);
    }

    public Map<String, CompiledWorkflowSummary> getCompiledWorkflowSummariesByWorkflowIds(Set<String> workflowIds) {
        return stateManager.getCompiledWorkflowSummariesByWorkflowIds(workflowIds);
    }

    public Map<String, WorkflowRunSnapshot> getRuns() {
        return stateManager.getWorkflowRuns();
    }

    public Map<String, WorkflowRunSnapshot> getRunsByWorkflowIds(Set<String> workflowIds) {
        return stateManager.getWorkflowRunsByWorkflowIds(workflowIds);
    }

    public WorkflowRunSnapshot getRun(String workflowRunId) {
        return stateManager.getWorkflowRun(workflowRunId);
    }

    public Map<String, TaskRunSnapshot> getTaskRuns(String workflowRunId) {
        return stateManager.getTaskRuns(workflowRunId);
    }

    public WorkflowRunOperationResult getWorkflowRunAndTaskRuns(String workflowRunId) {
        WorkflowRunSnapshot workflowRunSnapshot = getRun(workflowRunId);
        Map<String, TaskRunSnapshot> taskRunSnapshots = getTaskRuns(workflowRunId);

        return new WorkflowRunOperationResult(workflowRunSnapshot, taskRunSnapshots);
    }

    public WorkflowRunSnapshot cancelRun(String workflowRunId, String cancellationReason) {
        return stateManager.cancelWorkflow(workflowRunId, cancellationReason, clock.instant());
    }

    public WorkflowRunOperationResult cancelWorkflowRunAndGetFullResult(String workflowId, String cancellationReason) {
        WorkflowRunSnapshot workflowRunSnapshot = cancelRun(workflowId, cancellationReason);
        Map<String, TaskRunSnapshot> taskRunSnapshots = getTaskRuns(workflowRunSnapshot.getWorkflowRunId());

        return new WorkflowRunOperationResult(workflowRunSnapshot, taskRunSnapshots);
    }

    public WorkflowRunSnapshot awaitWorkflowCompletion(String workflowRunId) throws InterruptedException {
        while (true) {

            WorkflowRunSnapshot workflowRun = stateManager.getWorkflowRun(workflowRunId);

            if (workflowRun.getWorkflowRunStatus().isTerminal()) {
                return workflowRun;
            }

            Thread.sleep(500);
        }
    }

    public void scheduleStartupWakeUps() {
        List<String> startedWorkflowRunIds = stateManager.getStartedWorkflowRunIds();

        for (String workflowRunId : startedWorkflowRunIds) {
            List<Instant> workflowWakeUpTimes = stateManager.getWorkflowWakeUpTimes(workflowRunId);

            for (Instant workflowWakeUpTime : workflowWakeUpTimes) {
                workflowWakeUpService.requestScheduledAdvance(workflowRunId, workflowWakeUpTime);
            }
        }
    }

    public void advanceStartedWorkflowRuns() {
        List<String> startedWorkflowRunIds = stateManager.getStartedWorkflowRunIds();

        for (String workflowRunId : startedWorkflowRunIds) {
            workflowAdvanceDispatcher.requestAdvance(workflowRunId);
        }
    }

    @Override
    public void close() {
        closeables.close();
    }
}