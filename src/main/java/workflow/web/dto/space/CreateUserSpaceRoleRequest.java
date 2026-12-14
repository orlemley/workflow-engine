package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.UUID;

public class CreateUserSpaceRoleRequest {
    public UUID userId;
    public String spaceId;
    public SpaceRole spaceRole;

    public CreateUserSpaceRoleRequest(UUID userId, String spaceId, SpaceRole spaceRole) {
        this.userId = userId;
        this.spaceId = spaceId;
        this.spaceRole = spaceRole;
    }
}