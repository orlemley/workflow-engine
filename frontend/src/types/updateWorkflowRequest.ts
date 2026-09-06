import type {WorkflowDefinitionDto} from "./workflowDefinitionDto.ts";
import type {WorkflowLayoutDto} from "./workflowLayoutDto.ts";

export type UpdateWorkflowRequest = {
    name: string;
    expectedVersion: number;
    workflowDefinition: WorkflowDefinitionDto;
    workflowLayout: WorkflowLayoutDto;
};