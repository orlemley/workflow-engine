// I am just doing this to not have to maintain two separate lists. This allows me to get the type from the list directly.
export const SPACE_ROLES = [
    "OWNER",
    "ADMIN",
    "MEMBER"
] as const;

export type SpaceRole = typeof SPACE_ROLES[number];