package workflow.web.dto.space;

import workflow.web.persistence.authorization.SpaceRole;

import java.util.List;
import java.util.UUID;

public class UserSpaceRolesResponse {
    public UUID userId;
    public String userName;
    public List<SpaceRole> spaceRoles;

    public UserSpaceRolesResponse(UUID userId, String userName, List<SpaceRole> spaceRoles) {
        this.userId = userId;
        this.userName = userName;
        this.spaceRoles = spaceRoles;
    }
}