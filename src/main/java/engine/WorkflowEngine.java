package engine;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import engine.compilation.CompiledWorkflow;
import engine.compilation.WorkflowCompiler;
import engine.execution.WorkflowAdvanceDispatcher;
import engine.state.CompiledWorkflowSnapshot;
import engine.state.TaskRunSnapshot;
import engine.workflow.WorkflowDefinition;
import engine.state.ExecutionStateManager;
import engine.state.WorkflowRunSnapshot;

public class WorkflowEngine implements AutoCloseable {
    private final WorkflowCompiler workflowCompiler;
    private final ExecutionStateManager stateManager;
    private final WorkflowAdvanceDispatcher workflowAdvanceDispatcher;
    private final WorkflowEngineCloseables closeables;

    public WorkflowEngine(WorkflowCompiler workflowCompiler, ExecutionStateManager stateManager, WorkflowAdvanceDispatcher workflowAdvanceDispatcher, WorkflowEngineCloseables closeables) {
        if (workflowCompiler == null) {
            throw new IllegalArgumentException("Workflow compiler cannot be null");
        }

        if (stateManager == null) {
            throw new IllegalArgumentException("Execution state manager cannot be null");
        }

        if (workflowAdvanceDispatcher == null) {
            throw new IllegalArgumentException("Workflow advance dispatcher cannot be null");
        }

        if (closeables == null) {
            throw new IllegalArgumentException("Workflow engine closeables cannot be null");
        }

        this.workflowCompiler = workflowCompiler;
        this.stateManager = stateManager;
        this.workflowAdvanceDispatcher = workflowAdvanceDispatcher;
        this.closeables = closeables;
    }

    public CompiledWorkflow compile(WorkflowDefinition workflowDefinition) {
        return workflowCompiler.compile(workflowDefinition);
    }

    public String submitWorkflow(WorkflowDefinition workflowDefinition) {
        return submitCompiledWorkflow(workflowCompiler.compile(workflowDefinition));
    }

    public String submitCompiledWorkflow(CompiledWorkflow compiledWorkflow) {
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = stateManager.storeCompiledWorkflow(compiledWorkflow.getId(), compiledWorkflow);

        return submitStoredCompiledWorkflow(compiledWorkflowSnapshot.getCompiledWorkflowId());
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

    public WorkflowRunSnapshot getRun(String workflowRunId) {
        return stateManager.getWorkflowRun(workflowRunId);
    }

    public Map<String, TaskRunSnapshot> getTaskRuns(String workflowRunId) {
        return stateManager.getTaskRuns(workflowRunId);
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

    @Override
    public void close() {
        closeables.close();
    }
}