import type {WorkflowDefinitionDto} from "./workflowDefinitionDto.ts";
import type {WorkflowLayoutDto} from "./workflowLayoutDto.ts";

export type CreateWorkflowRequest = {
    name: string;
    workflowDefinition: WorkflowDefinitionDto;
    workflowLayout: WorkflowLayoutDto;
};