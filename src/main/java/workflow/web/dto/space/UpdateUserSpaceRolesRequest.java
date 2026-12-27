package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.List;
import java.util.UUID;

public class UpdateUserSpaceRolesRequest {
    public UUID userId;
    public List<SpaceRole> spaceRoles;

    public UpdateUserSpaceRolesRequest(UUID userId, List<SpaceRole> spaceRoles) {
        this.userId = userId;
        this.spaceRoles = spaceRoles;
    }
}