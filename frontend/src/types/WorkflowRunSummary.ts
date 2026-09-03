export type WorkflowRunSummary = {
    workflowRunId: string;
    compiledWorkflowId: string;
    workflowRunStatus: string;
    creationTime: string;
    startTime: string | null;
    completionTime: string | null;
};