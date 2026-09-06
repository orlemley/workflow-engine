export type WorkflowResponse = {
    id: string;
    name: string;
    version: number;
    creationTime: string;
    updateTime: string;
    workflowDefinition: WorkflowDefinitionDto;
    workflowLayout: WorkflowLayoutDto;
};
