package workflow.web.services;

import org.springframework.stereotype.Service;
import workflow.engine.WorkflowEngine;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;
import workflow.web.dto.DependencyDto;
import workflow.web.dto.compiledworkflow.CompiledTaskSummaryDto;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;
import workflow.web.dto.compiledworkflow.CompiledWorkflowSummaryResponse;
import workflow.web.mappers.CompiledWorkflowMapper;

import java.util.*;

@Service
public class CompiledWorkflowService {
    private final WorkflowEngine workflowEngine;
    private final CompiledWorkflowMapper compiledWorkflowMapper;

    public CompiledWorkflowService(WorkflowEngine workflowEngine, CompiledWorkflowMapper compiledWorkflowMapper) {
        if (workflowEngine == null) {
            throw new IllegalArgumentException("Workflow engine cannot be null");
        }

        if (compiledWorkflowMapper == null) {
            throw new IllegalArgumentException("Compiled workflow mapper cannot be null");
        }

        this.workflowEngine = workflowEngine;
        this.compiledWorkflowMapper = compiledWorkflowMapper;
    }
    public CompiledWorkflowResponse getCompiledWorkflow(String compiledWorkflowId) {
        CompiledWorkflowSnapshot compiledWorkflowSnapshot = workflowEngine.getCompiledWorkflow(compiledWorkflowId);
        CompiledWorkflow compiledWorkflow = compiledWorkflowSnapshot.getCompiledWorkflow();

        Map<String, CompiledTask> compiledTasks = compiledWorkflow.getCompiledTasks();
        List<CompiledTaskSummaryDto> compiledTaskSummaryDtos = new ArrayList<>();

        for (CompiledTask compiledTask : compiledTasks.values()) {
            TaskType taskType = compiledTask.getType();

            CompiledTaskSummaryDto compiledTaskSummaryDto = new CompiledTaskSummaryDto(compiledTask.getTaskId(), taskType.getName(), taskType.getVersion());

            compiledTaskSummaryDtos.add(compiledTaskSummaryDto);
        }

        Set<Dependency> dependencies = compiledWorkflow.getDependencies();
        List<DependencyDto> dependencyDtos = new ArrayList<>();

        for (Dependency dependency : dependencies) {
            DependencyDto dependencyDto = new DependencyDto(dependency.getPrerequisiteTaskId(), dependency.getDependentTaskId());

            dependencyDtos.add(dependencyDto);
        }

        return new CompiledWorkflowResponse(compiledWorkflowSnapshot.getCompiledWorkflowId(), compiledWorkflowSnapshot.getWorkflowId(), compiledTaskSummaryDtos, dependencyDtos, compiledWorkflowSnapshot.getCreationTime());
    }

    public List<CompiledWorkflowSummaryResponse> getCompiledWorkflows() {
        Map<String, CompiledWorkflowSnapshot> compiledWorkflowSnapshots = workflowEngine.getCompiledWorkflows();
        List<CompiledWorkflowSummaryResponse> compiledWorkflowSummaryResponses = new ArrayList<>();

        for (CompiledWorkflowSnapshot compiledWorkflowSnapshot : compiledWorkflowSnapshots.values()) {
            CompiledWorkflowSummaryResponse compiledWorkflowSummaryResponse = new CompiledWorkflowSummaryResponse(compiledWorkflowSnapshot.getCompiledWorkflowId(), compiledWorkflowSnapshot.getWorkflowId(), compiledWorkflowSnapshot.getCreationTime());

            compiledWorkflowSummaryResponses.add(compiledWorkflowSummaryResponse);
        }

        return compiledWorkflowSummaryResponses;
    }
}