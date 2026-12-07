package workflow.web.persistence.authorization;

import workflow.web.persistence.user.DatabaseUserRepository;

import javax.sql.DataSource;
import java.util.EnumSet;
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
}