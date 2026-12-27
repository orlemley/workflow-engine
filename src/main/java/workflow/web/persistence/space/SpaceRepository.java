package workflow.web.persistence.space;

import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.space.DeleteUserSpaceRoleRequest;
import workflow.web.dto.space.UpdateSpaceRequest;
import workflow.web.persistence.authorization.SpaceRole;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface SpaceRepository {
    Optional<Space> findSpace(
            String spaceId
    );

    Space createSpace(
            CreateSpaceRequest createSpaceRequest
    );

    UserSpaceRoleIds createUserSpaceRole(
            String spaceId,
            CreateUserSpaceRoleRequest createUserSpaceRoleRequest
    );

    boolean deleteUserSpaceRole(
            String spaceId,
            DeleteUserSpaceRoleRequest deleteUserSpaceRoleRequest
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

    List<SpaceRole> getRolesForUserSpace(
            UUID userId,
            String spaceId
    );

    List<UserSpaceRoleIds> addUserSpaceRoles(
            UUID userId,
            String spaceId,
            Set<SpaceRole> spaceRoles
    );

    List<UserSpaceRoleIds> deleteUserSpaceRoles(
            UUID userId,
            String spaceId,
            Set<SpaceRole> spaceRoles
    );

    boolean hasSpaceRole(
            UUID userId,
            String spaceId,
            SpaceRole spaceRole
    );
}