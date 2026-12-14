package workflow.web.persistence.space;

import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.space.UpdateSpaceRequest;

import java.util.List;
import java.util.Optional;

public interface SpaceRepository {
    Optional<Space> findSpace(
            String spaceId
    );

    Space createSpace(
            CreateSpaceRequest createSpaceRequest
    );

    UserSpaceRoleIds createUserSpaceRole(
        CreateUserSpaceRoleRequest createUserSpaceRoleRequest
    );

    SpaceUpdateResult updateSpace(
            String spaceId,
            UpdateSpaceRequest updateSpaceRequest
    );

    boolean deleteSpace(
            String spaceId
    );

    List<UserSpaceRoles> getSpaceRoles(
            String spaceId
    );
}