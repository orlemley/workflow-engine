package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.engine.compilation.CompiledTask;
import workflow.engine.compilation.CompiledWorkflow;
import workflow.engine.state.CompiledWorkflowSnapshot;
import workflow.engine.task.TaskType;
import workflow.engine.workflow.Dependency;
import workflow.web.dto.DependencyDto;
import workflow.web.dto.compiledworkflow.CompiledTaskSummaryDto;
import workflow.web.dto.compiledworkflow.CompiledWorkflowResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class CompiledWorkflowMapper {
    public CompiledWorkflowResponse convertToCompiledWorkflowResponse(CompiledWorkflowSnapshot compiledWorkflowSnapshot) {
        if (compiledWorkflowSnapshot == null) {
            throw new IllegalArgumentException("Compiled workflow snapshot cannot be null");
        }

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

        return new CompiledWorkflowResponse(compiledWorkflowSnapshot.getCompiledWorkflowId(), compiledWorkflowSnapshot.getWorkflowId(), compiledWorkflowSnapshot.getWorkflowName(), compiledTaskSummaryDtos, dependencyDtos, compiledWorkflowSnapshot.getCreationTime());
    }
}