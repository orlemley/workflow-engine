package workflow.web.persistence.workflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.datasource.DataSourceUtils;
import workflow.web.dto.workflow.*;
import workflow.web.persistence.PersistenceUtilities;
import workflow.web.persistence.UpdateStatus;
import workflow.web.persistence.authorization.AuthorizationStorageException;
import workflow.web.persistence.authorization.WorkflowPermission;
import workflow.web.persistence.authorization.WorkflowRole;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

public class DatabaseWorkflowDefinitionRepository implements WorkflowDefinitionRepository {
    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public DatabaseWorkflowDefinitionRepository(DataSource dataSource, ObjectMapper objectMapper, Clock clock) {
        this.dataSource = dataSource;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Override
    public StoredWorkflowDefinition createWorkflowDefinition(CreateWorkflowRequest createWorkflowRequest, String resolvedSpaceId) {
        String sql = """
                INSERT INTO workflow_definitions (
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id
                )
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb, ?)
                RETURNING
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id,
                    archive_time
                """;

        String workflowId = UUID.randomUUID().toString();

        WorkflowDefinitionDto workflowDefinition = createWorkflowRequest.workflowDefinition;
        WorkflowLayoutDto workflowLayout = createWorkflowRequest.workflowLayout;

        String workflowDefinitionJson;
        String workflowLayoutJson;
        try {
            workflowDefinitionJson = objectMapper.writeValueAsString(workflowDefinition);
            workflowLayoutJson = objectMapper.writeValueAsString(workflowLayout);
        } catch (JsonProcessingException jsonProcessingException) {
            throw new WorkflowDefinitionStorageException(jsonProcessingException.getMessage(), jsonProcessingException);
        }

        // Update time will be updated here to this since I am considering creation an update
        Instant currentTime = clock.instant();
        String name = createWorkflowRequest.name;
        long version = 1L;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, workflowId);
            statement.setString(2, name);
            statement.setLong(3, version);
            statement.setObject(4, currentTime.atOffset(ZoneOffset.UTC));
            statement.setObject(5, currentTime.atOffset(ZoneOffset.UTC));
            statement.setString(6, workflowDefinitionJson);
            statement.setString(7, workflowLayoutJson);
            statement.setString(8, resolvedSpaceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    throw new IllegalStateException("Could not create workflow");
                }

                return mapWorkflowDefinition(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public UserWorkflowRoleIds createUserWorkflowRole(String workflowId, CreateUserWorkflowRoleRequest createUserWorkflowRoleRequest) {
        String sql = """
                INSERT INTO user_workflows (user_id, workflow_id, role)
                VALUES (?, ?, ?)
                RETURNING user_id, workflow_id, role
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, createUserWorkflowRoleRequest.userId);
            statement.setString(2, workflowId);
            statement.setString(3, String.valueOf(createUserWorkflowRoleRequest.workflowRole));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    // Should never happen because JDBC should throw SQLException on a conflict
                    throw new IllegalStateException("Could not create workflow");
                }

                return mapUserWorkflowRoleIds(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public Optional<StoredWorkflowDefinition> findWorkflowDefinition(String workflowId) {
        String sql = """
                SELECT
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id,
                    archive_time
                FROM workflow_definitions
                WHERE workflow_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, workflowId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapWorkflowDefinition(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public Optional<StoredWorkflowDefinition> findWorkflowDefinitionForUpdate(String workflowId) {
        String sql = """
                SELECT
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id,
                    archive_time
                FROM workflow_definitions
                WHERE workflow_id = ?
                FOR UPDATE
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, workflowId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapWorkflowDefinition(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    public List<StoredWorkflowDefinition> getWorkflowDefinitions() {
        String sql = """
                SELECT
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id,
                    archive_time
                FROM workflow_definitions
                WHERE archive_time IS NULL
                """;

        try (
                Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
        ) {
            try (ResultSet resultSet = statement.executeQuery(sql)) {
                List<StoredWorkflowDefinition> workflowDefinitions = new ArrayList<>();

                while (resultSet.next()) {
                    StoredWorkflowDefinition workflowDefinition = mapWorkflowDefinition(resultSet);

                    workflowDefinitions.add(workflowDefinition);
                }

                return workflowDefinitions;
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<StoredWorkflowDefinition> getAuthorizedWorkflowDefinitions(UUID userId, WorkflowPermission workflowPermission) {
        String sql = """
                SELECT
                    wd.workflow_id,
                    wd.name,
                    wd.version,
                    wd.creation_time,
                    wd.update_time,
                    wd.workflow_definition,
                    wd.workflow_layout,
                    wd.space_id,
                    wd.archive_time
                FROM workflow_definitions wd
                WHERE EXISTS (
                    SELECT 1
                    FROM effective_workflow_permissions ewp
                    WHERE ewp.workflow_id = wd.workflow_id
                        AND ewp.user_id = ?
                        AND ewp.workflow_permission = ?
                )
                    AND wd.archive_time IS NULL
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setObject(1, userId);
            statement.setString(2, String.valueOf(workflowPermission));

            try (ResultSet resultSet = statement.executeQuery()) {
                List<StoredWorkflowDefinition> storedWorkflowDefinitions = new ArrayList<>();

                while(resultSet.next()) {
                    storedWorkflowDefinitions.add(mapWorkflowDefinition(resultSet));
                }

                return storedWorkflowDefinitions;
            }
        } catch (SQLException sqlException) {
            throw new AuthorizationStorageException(sqlException.getMessage(), sqlException);
        }
    }

    public WorkflowUpdateResult updateWorkflowDefinition(String workflowId, UpdateWorkflowRequest updateWorkflowRequest) {
        String updateSql = """
                UPDATE workflow_definitions
                SET
                    name = ?,
                    version = version + 1,
                    update_time = ?,
                    workflow_definition = ?::jsonb,
                    workflow_layout = ?::jsonb
                WHERE workflow_id = ?
                    AND version = ?
                    AND archive_time IS NULL
                RETURNING
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout,
                    space_id,
                    archive_time
                """;

        String failureReasonSql = """
                SELECT archive_time
                FROM workflow_definitions
                WHERE workflow_id = ?
                """;

        WorkflowDefinitionDto workflowDefinition = updateWorkflowRequest.workflowDefinition;
        WorkflowLayoutDto workflowLayout = updateWorkflowRequest.workflowLayout;

        String workflowDefinitionJson;
        String workflowLayoutJson;
        try {
            workflowDefinitionJson = objectMapper.writeValueAsString(workflowDefinition);
            workflowLayoutJson = objectMapper.writeValueAsString(workflowLayout);
        } catch (JsonProcessingException jsonProcessingException) {
            throw new WorkflowDefinitionStorageException(jsonProcessingException.getMessage(), jsonProcessingException);
        }

        // Update time will be updated here to this since I am considering creation an update
        Instant currentTime = clock.instant();

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement updateStatement = connection.prepareStatement(updateSql)
        ) {
            updateStatement.setString(1, updateWorkflowRequest.name);
            updateStatement.setObject(2, currentTime.atOffset(ZoneOffset.UTC));
            updateStatement.setString(3, workflowDefinitionJson);
            updateStatement.setString(4, workflowLayoutJson);
            updateStatement.setString(5, workflowId);
            updateStatement.setLong(6, updateWorkflowRequest.expectedVersion);

            try (ResultSet updateResultSet = updateStatement.executeQuery()) {
                if (!(updateResultSet.next())) {
                    try (PreparedStatement failureReasonStatement = connection.prepareStatement(failureReasonSql)) {
                        failureReasonStatement.setString(1, workflowId);

                        try (ResultSet failureReasonResultSet = failureReasonStatement.executeQuery()) {
                            UpdateStatus updateStatus;

                            if (!(failureReasonResultSet.next())) {
                                updateStatus = UpdateStatus.NOT_FOUND;
                            } else if (failureReasonResultSet.getObject("archive_time", OffsetDateTime.class) != null) {
                                updateStatus = UpdateStatus.ARCHIVED;
                            } else {
                                updateStatus = UpdateStatus.VERSION_CONFLICT;
                            }

                            return new WorkflowUpdateResult(null, updateStatus);
                        }
                    }
                }

                return new WorkflowUpdateResult(mapWorkflowDefinition(updateResultSet), UpdateStatus.UPDATED);
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    public boolean deleteWorkflowDefinition(String workflowId) {
        String sql = """
                UPDATE workflow_definitions
                SET archive_time = NOW()
                WHERE workflow_id = ?
                    AND archive_time IS NULL
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, workflowId);

            int updated = statement.executeUpdate();

            return updated > 0;
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public List<UserWorkflowRoles> getWorkflowRoles(String workflowId) {
        String sql = """
                SELECT u.user_id, u.user_name, ARRAY_AGG(uw.role) AS roles
                FROM user_workflows uw
                INNER JOIN users u
                    ON uw.user_id = u.user_id
                WHERE uw.workflow_id = ?
                GROUP BY u.user_id, u.user_name
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, workflowId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<UserWorkflowRoles> usersWorkflowRoles = new ArrayList<>();

                while(resultSet.next()) {
                    usersWorkflowRoles.add(mapUserWorkflowRoles(resultSet));
                }

                return usersWorkflowRoles;
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<WorkflowRole> getRolesForUserWorkflow(UUID userId, String workflowId) {
        String sql = """
                SELECT role
                FROM user_workflows
                WHERE user_id = ?
                    AND workflow_id = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId);
            statement.setString(2, workflowId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<WorkflowRole> workflowRoles = new ArrayList<>();

                while(resultSet.next()) {
                    workflowRoles.add(WorkflowRole.valueOf(resultSet.getString("role")));
                }

                return workflowRoles;
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public List<UserWorkflowRoleIds> addUserWorkflowRoles(UUID userId, String workflowId, Set<WorkflowRole> workflowRoles) {
        String sql = """
                INSERT INTO user_workflows (user_id, workflow_id, role)
                SELECT ?, ?, unnest(?)
                RETURNING
                    user_id,
                    workflow_id,
                    role
                """;

        Array workflowRolesArray = null;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            workflowRolesArray = connection.createArrayOf(
                    "text",
                    workflowRoles.stream()
                            .map(String::valueOf)
                            .toArray(String[]::new)
            );

            preparedStatement.setObject(1, userId);
            preparedStatement.setString(2, workflowId);
            preparedStatement.setArray(3, workflowRolesArray);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                List<UserWorkflowRoleIds> userWorkflowRoleIdsList = new ArrayList<>();

                while (resultSet.next()) {
                    userWorkflowRoleIdsList.add(mapUserWorkflowRoleIds(resultSet));
                }

                return userWorkflowRoleIdsList;
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);

            if (workflowRolesArray != null) {
                try {
                    workflowRolesArray.free();
                } catch (SQLException sqlException) {
                    throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
                }
            }
        }
    }

    @Override
    public List<UserWorkflowRoleIds> deleteUserWorkflowRoles(UUID userId, String workflowId, Set<WorkflowRole> workflowRoles) {
        String sql = """
                DELETE FROM user_workflows
                WHERE user_id = ?
                    AND workflow_id = ?
                    AND role = ANY(?)
                RETURNING
                    user_id,
                    workflow_id,
                    role
                """;

        Array workflowRolesArray = null;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            workflowRolesArray = connection.createArrayOf(
                    "text",
                    workflowRoles.stream()
                            .map(String::valueOf)
                            .toArray(String[]::new)
            );

            preparedStatement.setObject(1, userId);
            preparedStatement.setString(2, workflowId);
            preparedStatement.setArray(3, workflowRolesArray);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                List<UserWorkflowRoleIds> userWorkflowRoleIdsList = new ArrayList<>();

                while (resultSet.next()) {
                    userWorkflowRoleIdsList.add(mapUserWorkflowRoleIds(resultSet));
                }

                return userWorkflowRoleIdsList;
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);

            if (workflowRolesArray != null) {
                try {
                    workflowRolesArray.free();
                } catch (SQLException sqlException) {
                    throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
                }
            }
        }
    }

    // Use only for desktop version
    // Do not use on database with multiple users
    @Override
    public int addDefaultSpaceIdToWorkflows(String spaceId) {
        String sql = """
                UPDATE workflow_definitions
                SET space_id = ?
                WHERE space_id IS NULL
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, spaceId);

            int updated = statement.executeUpdate();
            return updated;
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private StoredWorkflowDefinition mapWorkflowDefinition(ResultSet resultSet) {
        try {
            String workflowDefinitionJson = resultSet.getString("workflow_definition");
            String workflowLayoutJson = resultSet.getString("workflow_layout");

            WorkflowDefinitionDto workflowDefinition;
            WorkflowLayoutDto workflowLayout;

            try {
                workflowDefinition = objectMapper.readValue(workflowDefinitionJson, WorkflowDefinitionDto.class);
                workflowLayout = objectMapper.readValue(workflowLayoutJson, WorkflowLayoutDto.class);
            } catch (JsonProcessingException jsonProcessingException) {
                throw new WorkflowDefinitionStorageException(jsonProcessingException.getMessage(), jsonProcessingException);
            }

            OffsetDateTime archiveTime = resultSet.getObject("archive_time", OffsetDateTime.class);

            return new StoredWorkflowDefinition(
                    resultSet.getString("workflow_id"),
                    resultSet.getString("name"),
                    resultSet.getLong("version"),
                    resultSet.getObject("creation_time", OffsetDateTime.class).toInstant(),
                    resultSet.getObject("update_time", OffsetDateTime.class).toInstant(),
                    archiveTime == null ? null : archiveTime.toInstant(),
                    workflowDefinition,
                    workflowLayout,
                    resultSet.getString("space_id")
            );
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private UserWorkflowRoles mapUserWorkflowRoles(ResultSet resultSet) {
        try {
            return new UserWorkflowRoles(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("user_name"),
                    PersistenceUtilities.getRoleList(resultSet.getArray("roles"), WorkflowRole.class)
            );
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private UserWorkflowRoleIds mapUserWorkflowRoleIds(ResultSet resultSet) {
        try {
            return new UserWorkflowRoleIds(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("workflow_id"),
                    WorkflowRole.valueOf(resultSet.getString("role"))
            );
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }
}