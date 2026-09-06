import type {TaskDefinitionDto} from "./taskDefinitionDto.ts";
import type {DependencyDto} from "./dependencyDto.ts";

export type WorkflowDefinitionDto = {
    taskDefinitionDtos: TaskDefinitionDto[];
    dependencyDtos: DependencyDto[];
};
