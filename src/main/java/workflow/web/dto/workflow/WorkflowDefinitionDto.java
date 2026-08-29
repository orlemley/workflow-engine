package workflow.web.dto.workflow;

import workflow.web.dto.DependencyDto;

import java.util.List;

public class WorkflowDefinitionDto {
    public List<TaskDefinitionDto> taskDefinitionDtos;
    public List<DependencyDto> dependencyDtos;

    public WorkflowDefinitionDto(List<TaskDefinitionDto> taskDefinitionDtos, List<DependencyDto> dependencyDtos) {
        this.taskDefinitionDtos = taskDefinitionDtos;
        this.dependencyDtos = dependencyDtos;
    }
}