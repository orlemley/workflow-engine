import type {WorkflowTaskNode} from "./workflowTaskNode.ts";
import type {Edge} from "@xyflow/react";

export type PendingWorkflowSave = {
    workflowId: string | undefined;
    workflowVersion: number | null;
    workflowName: string;
    nodes: WorkflowTaskNode[];
    edges: Edge[];
    savedSnapshot: string;
};