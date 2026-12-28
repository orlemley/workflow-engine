import type {SpaceRole} from "./spaceRole.ts";

export type CreateUserSpaceRoleRequest = {
    userId: string;
    spaceRole: SpaceRole;
}