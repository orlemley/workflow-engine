import type {WorkflowDefinitionDto} from "./workflowDefinitionDto.ts";
import type {WorkflowLayoutDto} from "./workflowLayoutDto.ts";

export type WorkflowResponse = {
    id: string;
    name: string;
    version: number;
    creationTime: string;
    updateTime: string;
    archiveTime: string | null;
    workflowDefinition: WorkflowDefinitionDto;
    workflowLayout: WorkflowLayoutDto;
    spaceId: string;
};
