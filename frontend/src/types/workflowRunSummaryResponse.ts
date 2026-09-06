import type {WorkflowRunStatus} from "./workflowRunStatus.ts";

export type WorkflowRunSummaryResponse = {
    workflowRunId: string;
    compiledWorkflowId: string;
    workflowRunStatus: WorkflowRunStatus;
    creationTime: string;
    startTime: string | null;
    completionTime: string | null;
};