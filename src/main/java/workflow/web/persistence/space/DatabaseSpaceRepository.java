package workflow.web.persistence.space;

import org.springframework.jdbc.datasource.DataSourceUtils;
import workflow.web.dto.space.CreateSpaceRequest;
import workflow.web.dto.space.CreateUserSpaceRoleRequest;
import workflow.web.dto.space.DeleteUserSpaceRoleRequest;
import workflow.web.dto.space.UpdateSpaceRequest;
import workflow.web.persistence.PersistenceUtilities;
import workflow.web.persistence.UpdateStatus;
import workflow.web.persistence.authorization.SpaceRole;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

public class DatabaseSpaceRepository implements SpaceRepository {
    private final DataSource dataSource;

    public DatabaseSpaceRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public Optional<Space> findSpace(String spaceId) {
        String sql = """
                SELECT
                    space_id,
                    space_name,
                    version
                FROM spaces
                WHERE space_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, spaceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapSpace(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public Space createSpace(CreateSpaceRequest createSpaceRequest) {
        String sql = """
                INSERT INTO spaces (space_id, space_name, version)
                VALUES (?, ?, ?)
                RETURNING
                    space_id,
                    space_name,
                    version
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            String spaceId = UUID.randomUUID().toString();
            long version = 1L;

            statement.setString(1, spaceId);
            statement.setString(2, createSpaceRequest.spaceName);
            statement.setLong(3, version);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    // Should never happen because JDBC should throw SQLException on a conflict
                    throw new IllegalStateException("Could not create space");
                }

                return mapSpace(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public UserSpaceRoleIds createUserSpaceRole(String spaceId, CreateUserSpaceRoleRequest createUserSpaceRoleRequest) {
        String sql = """
                INSERT INTO user_spaces (user_id, space_id, role)
                VALUES (?, ?, ?)
                RETURNING user_id, space_id, role
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, createUserSpaceRoleRequest.userId);
            statement.setString(2, spaceId);
            statement.setString(3, String.valueOf(createUserSpaceRoleRequest.spaceRole));

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    // Should never happen because JDBC should throw SQLException on a conflict
                    throw new IllegalStateException("Could not create space");
                }

                return mapUserSpaceRoleIds(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public boolean deleteUserSpaceRole(String spaceId, DeleteUserSpaceRoleRequest deleteUserSpaceRoleRequest) {
        String sql = """
                DELETE FROM user_spaces
                WHERE user_id = ?
                    AND space_id = ?
                    AND role = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, deleteUserSpaceRoleRequest.userId);
            statement.setString(2, spaceId);
            statement.setString(3, String.valueOf(deleteUserSpaceRoleRequest.spaceRole));

            int updated = statement.executeUpdate();

            return updated > 0;
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public SpaceUpdateResult updateSpace(String spaceId, UpdateSpaceRequest updateSpaceRequest) {
        String updateSql = """
                UPDATE spaces 
                SET
                    space_name = ?,
                    version = version + 1
                WHERE space_id = ?
                    AND version = ?
                RETURNING
                    space_id,
                    space_name,
                    version
                """;

        String failureReasonSql = """
                SELECT 1
                FROM spaces
                WHERE space_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement updateStatement = connection.prepareStatement(updateSql)
        ) {

            updateStatement.setString(1, updateSpaceRequest.spaceName);
            updateStatement.setString(2, spaceId);
            updateStatement.setLong(3, updateSpaceRequest.expectedVersion);

            try (ResultSet updateResultSet = updateStatement.executeQuery()) {
                if (!(updateResultSet.next())) {
                    try (PreparedStatement failureReasonStatement = connection.prepareStatement(failureReasonSql)) {
                        failureReasonStatement.setString(1, spaceId);

                        try (ResultSet failureReasonResultSet = failureReasonStatement.executeQuery()) {
                            UpdateStatus updateStatus;

                            if (failureReasonResultSet.next()) {
                                updateStatus = UpdateStatus.VERSION_CONFLICT;
                            } else {
                                updateStatus = UpdateStatus.NOT_FOUND;
                            }

                            return new SpaceUpdateResult(null, updateStatus);
                        }
                    }
                }

                return new SpaceUpdateResult(mapSpace(updateResultSet), UpdateStatus.UPDATED);
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public boolean deleteSpace(String spaceId) {
        String sql = """
                DELETE FROM spaces
                WHERE space_id = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, spaceId);

            int updated = statement.executeUpdate();

            return updated > 0;
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<UserSpaceRoles> getSpaceRoles(String spaceId) {
        String sql = """
                SELECT u.user_id, u.user_name, ARRAY_AGG(us.role) AS roles
                FROM user_spaces us
                INNER JOIN users u
                    ON us.user_id = u.user_id
                WHERE us.space_id = ?
                GROUP BY u.user_id, u.user_name
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            statement.setString(1, spaceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<UserSpaceRoles> usersSpaceRoles = new ArrayList<>();

                while(resultSet.next()) {
                    usersSpaceRoles.add(mapUserSpaceRoles(resultSet));
                }

                return usersSpaceRoles;
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    @Override
    public List<SpaceRole> getRolesForUserSpace(UUID userId, String spaceId) {
        String sql = """
                SELECT role
                FROM user_spaces
                WHERE user_id = ?
                    AND space_id = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId);
            statement.setString(2, spaceId);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<SpaceRole> spaceRoles = new ArrayList<>();

                while(resultSet.next()) {
                    spaceRoles.add(SpaceRole.valueOf(resultSet.getString("role")));
                }

                return spaceRoles;
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public List<UserSpaceRoleIds> addUserSpaceRoles(UUID userId, String spaceId, Set<SpaceRole> spaceRoles) {
        String sql = """
                INSERT INTO user_spaces (user_id, space_id, role)
                SELECT ?, ?, unnest(?)
                RETURNING
                    user_id,
                    space_id,
                    role
                """;

        Array spaceRolesArray = null;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            spaceRolesArray = connection.createArrayOf(
                    "text",
                    spaceRoles.stream()
                            .map(String::valueOf)
                            .toArray(String[]::new)
            );

            preparedStatement.setObject(1, userId);
            preparedStatement.setString(2, spaceId);
            preparedStatement.setArray(3, spaceRolesArray);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                List<UserSpaceRoleIds> userSpaceRoleIdsList = new ArrayList<>();

                while (resultSet.next()) {
                    userSpaceRoleIdsList.add(mapUserSpaceRoleIds(resultSet));
                }

                return userSpaceRoleIdsList;
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);

            if (spaceRolesArray != null) {
                try {
                    spaceRolesArray.free();
                } catch (SQLException sqlException) {
                    throw new SpaceStorageException(sqlException.getMessage(), sqlException);
                }
            }
        }
    }

    @Override
    public List<UserSpaceRoleIds> deleteUserSpaceRoles(UUID userId, String spaceId, Set<SpaceRole> spaceRoles) {
        String sql = """
                DELETE FROM user_spaces
                WHERE user_id = ?
                    AND space_id = ?
                    AND role = ANY(?)
                RETURNING
                    user_id,
                    space_id,
                    role
                """;

        Array spaceRolesArray = null;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement preparedStatement = connection.prepareStatement(sql)) {
            spaceRolesArray = connection.createArrayOf(
                    "text",
                    spaceRoles.stream()
                            .map(String::valueOf)
                            .toArray(String[]::new)
            );

            preparedStatement.setObject(1, userId);
            preparedStatement.setString(2, spaceId);
            preparedStatement.setArray(3, spaceRolesArray);

            try (ResultSet resultSet = preparedStatement.executeQuery()) {
                List<UserSpaceRoleIds> userSpaceRoleIdsList = new ArrayList<>();

                while (resultSet.next()) {
                    userSpaceRoleIdsList.add(mapUserSpaceRoleIds(resultSet));
                }

                return userSpaceRoleIdsList;
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);

            if (spaceRolesArray != null) {
                try {
                    spaceRolesArray.free();
                } catch (SQLException sqlException) {
                    throw new SpaceStorageException(sqlException.getMessage(), sqlException);
                }
            }
        }
    }

    @Override
    public boolean hasSpaceRole(UUID userId, String spaceId, SpaceRole spaceRole) {
        String sql = """
                SELECT 1
                FROM user_spaces
                WHERE user_id = ?
                    AND space_id = ?
                    AND role = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId);
            statement.setString(2, spaceId);
            statement.setString(3, String.valueOf(spaceRole));

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private Space mapSpace(ResultSet resultSet) {
        try {
            return new Space(
                    resultSet.getString("space_id"),
                    resultSet.getString("space_name"),
                    resultSet.getLong("version")
            );
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private UserSpaceRoles mapUserSpaceRoles(ResultSet resultSet) {
        try {
            return new UserSpaceRoles(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("user_name"),
                    PersistenceUtilities.getRoleList(resultSet.getArray("roles"), SpaceRole.class)
            );
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private UserSpaceRoleIds mapUserSpaceRoleIds(ResultSet resultSet) {
        try {
            return new UserSpaceRoleIds(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("space_id"),
                    SpaceRole.valueOf(resultSet.getString("role"))
            );
        } catch (SQLException sqlException) {
            throw new SpaceStorageException(sqlException.getMessage(), sqlException);
        }
    }
}