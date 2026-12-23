package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.UUID;

public class UserSpaceRoleIdsResponse {
    public String spaceId;
    public UUID userId;
    public SpaceRole spaceRole;

    public UserSpaceRoleIdsResponse(String spaceId, UUID userId, SpaceRole spaceRole) {
        this.spaceId = spaceId;
        this.userId = userId;
        this.spaceRole = spaceRole;
    }
}