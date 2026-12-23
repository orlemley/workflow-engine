package workflow.web.mappers;

import org.springframework.stereotype.Component;
import workflow.web.dto.space.SpaceResponse;
import workflow.web.dto.space.UserSpaceRoleIdsResponse;
import workflow.web.dto.space.UserSpaceRolesResponse;
import workflow.web.persistence.space.Space;
import workflow.web.persistence.space.UserSpaceRoleIds;
import workflow.web.persistence.space.UserSpaceRoles;

@Component
public class SpaceMapper {
    public SpaceResponse convertToSpaceResponse(Space space) {
        return new SpaceResponse(
                space.getSpaceId(),
                space.getSpaceName(),
                space.getVersion()
        );
    }

    public UserSpaceRolesResponse convertToUserSpaceRolesResponse(UserSpaceRoles userSpaceRoles) {
        return new UserSpaceRolesResponse(
                userSpaceRoles.getUserId(),
                userSpaceRoles.getUserName(),
                userSpaceRoles.getSpaceRoles()
        );
    }

    public UserSpaceRoleIdsResponse convertToUserSpaceRoleIdsResponse(UserSpaceRoleIds userSpaceRoleIds) {
        return new UserSpaceRoleIdsResponse(
                userSpaceRoleIds.getSpaceId(),
                userSpaceRoleIds.getUserId(),
                userSpaceRoleIds.getSpaceRole()
        );
    }
}