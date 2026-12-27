package workflow.web.services.users;

import org.springframework.stereotype.Service;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.user.UserResponse;
import workflow.web.mappers.UserMapper;
import workflow.web.persistence.authorization.SpaceRole;
import workflow.web.persistence.space.SpaceRepository;
import workflow.web.persistence.user.User;
import workflow.web.persistence.user.UserRepository;
import workflow.web.persistence.workflow.WorkflowDefinitionRepository;

import java.util.Optional;
import java.util.UUID;

@Service
public class DesktopCompatibilityService {
    private final UserService userService;
    private final UserRepository userRepository;
    private final SpaceRepository spaceRepository;
    private final WorkflowDefinitionRepository workflowDefinitionRepository;
    private final UserMapper userMapper;

    public DesktopCompatibilityService(UserService userService, UserRepository userRepository, SpaceRepository spaceRepository, WorkflowDefinitionRepository workflowDefinitionRepository, UserMapper userMapper) {
        if (userService == null) {
            throw new IllegalArgumentException("User service cannot be null");
        }

        if (userRepository == null) {
            throw new IllegalArgumentException("User repository cannot be null");
        }

        if (spaceRepository == null) {
            throw new IllegalArgumentException("Space repository cannot be null");
        }

        if (workflowDefinitionRepository == null) {
            throw new IllegalArgumentException("Workflow definition repository cannot be null");
        }

        if (userMapper == null) {
            throw new IllegalArgumentException("User mapper cannot be null");
        }

        this.userService = userService;
        this.userRepository = userRepository;
        this.spaceRepository = spaceRepository;
        this.workflowDefinitionRepository = workflowDefinitionRepository;
        this.userMapper = userMapper;
    }


    public boolean ensureUserAndDefaultSpaceExist() {
        Optional<User> optionalUser = userRepository.findUserByIdentity("desktop", "desktop-user");

        UserResponse userResponse;

        if (optionalUser.isEmpty()) {
            userResponse = userService.createUserIfDoesNotExist("desktop", "desktop-user", "Local User");
        } else {
            userResponse = userMapper.convertToUserResponse(optionalUser.get());
        }

        UUID userId = userResponse.userId;
        String defaultSpaceId = userResponse.defaultSpaceId;

        if (!(spaceRepository.hasSpaceRole(userId, defaultSpaceId, SpaceRole.OWNER))) {
            spaceRepository.createUserSpaceRole(defaultSpaceId, new CreateUserSpaceRoleRequest(userId, SpaceRole.OWNER));
        }

        workflowDefinitionRepository.addDefaultSpaceIdToWorkflows(defaultSpaceId);

        return true;
    }

}