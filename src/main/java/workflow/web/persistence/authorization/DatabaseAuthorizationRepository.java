package workflow.web.persistence.authorization;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumSet;
import java.util.UUID;

public class DatabaseAuthorizationRepository implements AuthorizationRepository {
    private final DataSource dataSource;

    public DatabaseAuthorizationRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public EnumSet<WorkflowPermission> getPermissionsByUserAndWorkflow(UUID userId, String workflowId) {
        String sql = """
                SELECT workflow_permission
                FROM effective_workflow_permissions
                WHERE user_id = ?
                    AND workflow_id = ?
                """;
        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, userId);
            statement.setString(2, workflowId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return convertToEnumSet(resultSet, "workflow_permission", WorkflowPermission.class);
            }
        } catch (SQLException sqlException) {
            throw new AuthorizationStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public EnumSet<SpacePermission> getPermissionsByUserAndSpace(UUID userId, String spaceId) {
        String sql = """
                SELECT space_permission
                FROM user_spaces us
                LEFT JOIN space_role_permissions sp
                ON us.role = sp.space_role
                WHERE user_id = ?
                    AND space_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, userId);
            statement.setString(2, spaceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return convertToEnumSet(resultSet, "space_permission", SpacePermission.class);
            }
        } catch (SQLException sqlException) {
            throw new AuthorizationStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private static <T extends Enum<T>> EnumSet<T> convertToEnumSet(ResultSet resultSet, String column_name, Class<T> enumClass) {
        try {
            EnumSet<T> enumSet = EnumSet.noneOf(enumClass);

            while (resultSet.next()) {
                enumSet.add(Enum.valueOf(enumClass, resultSet.getString(column_name)));
            }

            return enumSet;
        } catch (SQLException sqlException) {
            throw new AuthorizationStorageException(sqlException.getMessage(), sqlException);
        }
    }
}