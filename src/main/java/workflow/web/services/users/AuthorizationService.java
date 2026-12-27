package workflow.web.services.users;

import org.springframework.stereotype.Service;
import workflow.web.exceptions.AuthorizationDeclinedException;
import workflow.web.persistence.authorization.AuthorizationRepository;
import workflow.web.persistence.authorization.SpacePermission;
import workflow.web.persistence.authorization.WorkflowPermission;
import workflow.web.security.currentuser.CurrentUserProvider;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

@Service
public class AuthorizationService {
    private final AuthorizationRepository authorizationRepository;
    private final CurrentUserProvider currentUserProvider;

    public AuthorizationService(AuthorizationRepository authorizationRepository, CurrentUserProvider currentUserProvider) {
        this.authorizationRepository = authorizationRepository;
        this.currentUserProvider = currentUserProvider;
    }

    public Set<String> getAuthorizedWorkflowIds(UUID userId, WorkflowPermission workflowPermission) {
        return authorizationRepository.getAuthorizedWorkflowIds(userId, workflowPermission);
    }

    public Set<String> getCurrentUserAuthorizedWorkflowIds(WorkflowPermission workflowPermission) {
        return authorizationRepository.getAuthorizedWorkflowIds(currentUserProvider.getCurrentUser().getUserId(), workflowPermission);
    }

    public boolean hasWorkflowPermission(UUID userId, String workflowId, WorkflowPermission workflowPermission) {
        EnumSet<WorkflowPermission> workflowPermissions = authorizationRepository.getPermissionsByUserAndWorkflow(userId, workflowId);

        return workflowPermissions.contains(workflowPermission);
    }

    public boolean currentUserHasWorkflowPermission(String workflowId, WorkflowPermission workflowPermission) {
        EnumSet<WorkflowPermission> workflowPermissions = authorizationRepository.getPermissionsByUserAndWorkflow(currentUserProvider.getCurrentUser().getUserId(), workflowId);

        return workflowPermissions.contains(workflowPermission);
    }

    public boolean hasSpacePermission(UUID userId, String spaceId, SpacePermission spacePermission) {
        EnumSet<SpacePermission> spacePermissions = authorizationRepository.getPermissionsByUserAndSpace(userId, spaceId);

        return spacePermissions.contains(spacePermission);
    }

    public boolean currentUserHasSpacePermission(String spaceId, SpacePermission spacePermission) {
        EnumSet<SpacePermission> spacePermissions = authorizationRepository.getPermissionsByUserAndSpace(currentUserProvider.getCurrentUser().getUserId(), spaceId);

        return spacePermissions.contains(spacePermission);
    }

    public void requireWorkflowPermission(UUID userId, String workflowId, WorkflowPermission workflowPermission) {
        if (hasWorkflowPermission(userId, workflowId, workflowPermission)) {
            return;
        } else {
            throw new AuthorizationDeclinedException("Need workflow permission '" + workflowPermission + "' to perform this action");
        }
    }

    public void requireWorkflowPermission(String workflowId, WorkflowPermission workflowPermission) {
        if (currentUserHasWorkflowPermission(workflowId, workflowPermission)) {
            return;
        } else {
            throw new AuthorizationDeclinedException("Need workflow permission '" + workflowPermission + "' to perform this action");
        }
    }

    public void requireSpacePermission(UUID userId, String workflowId, SpacePermission spacePermission) {
        if (hasSpacePermission(userId, workflowId, spacePermission)) {
            return;
        } else {
            throw new AuthorizationDeclinedException("Need space permission '" + spacePermission + "' to perform this action");
        }
    }

    public void requireSpacePermission(String workflowId, SpacePermission spacePermission) {
        if (currentUserHasSpacePermission(workflowId, spacePermission)) {
            return;
        } else {
            throw new AuthorizationDeclinedException("Need space permission '" + spacePermission + "' to perform this action");
        }
    }
}