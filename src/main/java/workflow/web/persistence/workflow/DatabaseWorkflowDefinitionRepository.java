package workflow.web.persistence.workflow;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import workflow.web.dto.workflow.CreateWorkflowRequest;
import workflow.web.dto.workflow.UpdateWorkflowRequest;
import workflow.web.dto.workflow.WorkflowDefinitionDto;
import workflow.web.dto.workflow.WorkflowLayoutDto;
import workflow.web.persistence.authorization.AuthorizationStorageException;
import workflow.web.persistence.authorization.WorkflowPermission;

import javax.sql.DataSource;
import java.sql.*;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
    public StoredWorkflowDefinition createWorkflowDefinition(CreateWorkflowRequest createWorkflowRequest) {
        String sql = """
                INSERT INTO workflow_definitions (
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout
                )
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb)
                RETURNING
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout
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

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, workflowId);
            statement.setString(2, name);
            statement.setLong(3, version);
            statement.setObject(4, currentTime.atOffset(ZoneOffset.UTC));
            statement.setObject(5, currentTime.atOffset(ZoneOffset.UTC));
            statement.setString(6, workflowDefinitionJson);
            statement.setString(7, workflowLayoutJson);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    throw new IllegalStateException("Could not create workflow");
                }

                return mapWorkflowDefinition(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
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
                    workflow_layout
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

    public List<StoredWorkflowDefinition> getWorkflowDefinitions() {
        String sql = """
                SELECT
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout
                FROM workflow_definitions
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
                    wd.workflow_layout
                FROM workflow_definitions wd
                WHERE EXISTS (
                    SELECT 1
                    FROM effective_workflow_permissions ewp
                    WHERE ewp.workflow_id = wd.workflow_id
                        AND ewp.user_id = ?
                        AND ewp.workflow_permission = ?
                )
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
                RETURNING
                    workflow_id,
                    name,
                    version,
                    creation_time,
                    update_time,
                    workflow_definition,
                    workflow_layout
                """;

        String failureReasonSql = """
                SELECT 1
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

                            if (failureReasonResultSet.next()) {
                                updateStatus = UpdateStatus.VERSION_CONFLICT;
                            } else {
                                updateStatus = UpdateStatus.NOT_FOUND;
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
                DELETE FROM workflow_definitions
                WHERE workflow_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, workflowId);

            int updated = statement.executeUpdate();

            return updated > 0;
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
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

            return new StoredWorkflowDefinition(
                    resultSet.getString("workflow_id"),
                    resultSet.getString("name"),
                    resultSet.getLong("version"),
                    resultSet.getObject("creation_time", OffsetDateTime.class).toInstant(),
                    resultSet.getObject("update_time", OffsetDateTime.class).toInstant(),
                    workflowDefinition,
                    workflowLayout
            );
        } catch (SQLException sqlException) {
            throw new WorkflowDefinitionStorageException(sqlException.getMessage(), sqlException);
        }
    }
}