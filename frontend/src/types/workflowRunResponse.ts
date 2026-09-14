import type {WorkflowRunStatus} from "./workflowRunStatus.ts";
import type {TaskRunResponse} from "./taskRunResponse.ts";

export type WorkflowRunResponse = {
    workflowRunId: string;
    compiledWorkflowId: string;
    workflowId: string;
    workflowName: string;
    workflowRunStatus: WorkflowRunStatus;
    creationTime: string;
    startTime: string | null;
    completionTime: string | null;
    cancellationReason: string | null;
    tasks: Record<string, TaskRunResponse>;
};