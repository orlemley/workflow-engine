package workflow.web.persistence.authorization;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

public interface AuthorizationRepository {
    EnumSet<WorkflowPermission> getPermissionsByUserAndWorkflow(
            UUID userId,
            String workflowId
    );

    EnumSet<SpacePermission> getPermissionsByUserAndSpace(
            UUID userId,
            String spaceId
    );

    Set<String> getAuthorizedWorkflowIds(
            UUID userId,
            WorkflowPermission workflowPermission
    );
}