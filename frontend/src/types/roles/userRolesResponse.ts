import type {Role} from "./Role.ts";

export type UserRolesResponse<T extends Role> = {
    userId: string;
    userName: string;
    roles: T[];
};