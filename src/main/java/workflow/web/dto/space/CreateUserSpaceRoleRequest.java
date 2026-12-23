package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.UUID;

public class CreateUserSpaceRoleRequest {
    public UUID userId;
    public SpaceRole spaceRole;

    public CreateUserSpaceRoleRequest(UUID userId, SpaceRole spaceRole) {
        this.userId = userId;
        this.spaceRole = spaceRole;
    }
}