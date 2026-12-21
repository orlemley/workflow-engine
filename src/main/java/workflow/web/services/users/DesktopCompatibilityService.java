package workflow.web.services.users;

import org.springframework.stereotype.Service;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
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

    public DesktopCompatibilityService(UserService userService, UserRepository userRepository, SpaceRepository spaceRepository, WorkflowDefinitionRepository workflowDefinitionRepository) {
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

        this.userService = userService;
        this.userRepository = userRepository;
        this.spaceRepository = spaceRepository;
        this.workflowDefinitionRepository = workflowDefinitionRepository;
    }


    public boolean ensureUserAndDefaultSpaceExist() {
        Optional<User> optionalUser = userRepository.findUserByIdentity("desktop", "desktop-user");

        User user;

        if (optionalUser.isEmpty()) {
            user = userService.createUserIfDoesNotExist("desktop", "desktop-user", "Local User");
        } else {
            user = optionalUser.get();
        }

        UUID userId = user.getUserId();
        String defaultSpaceId = user.getDefaultSpaceId();

        if (!(spaceRepository.hasSpaceRole(userId, defaultSpaceId, SpaceRole.OWNER))) {
            spaceRepository.createUserSpaceRole(new CreateUserSpaceRoleRequest(userId, defaultSpaceId, SpaceRole.OWNER));
        }

        workflowDefinitionRepository.addDefaultSpaceIdToWorkflows(defaultSpaceId);

        return true;
    }

}