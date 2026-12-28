import type {WorkflowRole} from "./workflowRole.ts";

export type CreateUserWorkflowRoleRequest = {
    userId: string;
    workflowRole: WorkflowRole;
}