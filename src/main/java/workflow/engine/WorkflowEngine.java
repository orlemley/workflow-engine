package workflow.engine;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.compilation.WorkflowCompiler;
import workflow.engine.execution.WorkflowAdvanceDispatcher;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.state.TaskRunSnapshot;
import workflow.engine.workflow.WorkflowDefinition;
import workflow.engine.state.ExecutionStateManager;
import workflow.engine.state.WorkflowRunSnapshot;
import workflow.web.dto.workflow.WorkflowDefinitionDto;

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

    public CompiledWorkflowSnapshot compileAndStoreWorkflow(WorkflowDefinition workflowDefinition) {
        CompiledWorkflow compiledWorkflow = compile(workflowDefinition);

        return stateManager.storeCompiledWorkflow(workflowDefinition.getId(), compiledWorkflow);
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

    public CompiledWorkflowSnapshot getCompiledWorkflow(String compiledWorkflowId) {
        return stateManager.getCompiledWorkflow(compiledWorkflowId);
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