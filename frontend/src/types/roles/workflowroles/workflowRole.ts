// I am just doing this to not have to maintain two separate lists. This allows me to get the type from the list directly.
export const WORKFLOW_ROLES = [
    "ADMIN",
    "EDITOR",
    "OPERATOR",
    "VIEWER"
] as const;

export type WorkflowRole = typeof WORKFLOW_ROLES[number];