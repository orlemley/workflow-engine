package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.UUID;

public class DeleteUserSpaceRoleRequest {
    public UUID userId;
    public SpaceRole spaceRole;

    public DeleteUserSpaceRoleRequest(UUID userId, SpaceRole spaceRole) {
        this.userId = userId;
        this.spaceRole = spaceRole;
    }
}