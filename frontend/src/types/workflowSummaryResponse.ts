export type WorkflowSummaryResponse = {
    id: string;
    name: string;
    version: number;
    creationTime: string;
    updateTime: string;
    archiveTime: string | null;
    spaceId: string;
};