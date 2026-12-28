import type {WorkflowRole} from "./workflowroles/workflowRole.ts";
import type {SpaceRole} from "./spaceroles/spaceRole.ts";

export type UserRolesResponseDto = {
    userId: string;
    userName: string;

} & (
    {workflowRoles: WorkflowRole[]; spaceRoles?: never}
    | {spaceRoles: SpaceRole[]; workflowRoles?: never}
);