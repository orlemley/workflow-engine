package workflow.web.persistence.user;

import org.springframework.jdbc.datasource.DataSourceUtils;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class DatabaseUserRepository implements UserRepository {
    private final DataSource dataSource;

    public DatabaseUserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public User getUserByIdentity(String issuer, String subject) {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("Issuer cannot be null or blank");
        }

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Subject cannot be null or blank");
        }

        String sql = """
                SELECT
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                FROM users
                WHERE issuer = ?
                    AND subject = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);
        try (PreparedStatement statement = connection.prepareStatement(sql);) {
            statement.setString(1, issuer);
            statement.setString(2, subject);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    throw new UserNotFoundException("User could not be found by OAuth issuer and subject");
                }

                return mapUser(resultSet);
            }
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public Optional<User> findUserByIdentity(String issuer, String subject) {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("Issuer cannot be null or blank");
        }

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Subject cannot be null or blank");
        }

        String sql = """
                SELECT
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                FROM users
                WHERE issuer = ?
                    AND subject = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql);) {
            statement.setString(1, issuer);
            statement.setString(2, subject);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public Optional<User> findUserByUserId(UUID userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        String sql = """
                SELECT
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                FROM users
                WHERE user_id = ?
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public Optional<User> findUserByUserIdForUpdate(UUID userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User id cannot be null");
        }

        String sql = """
                SELECT
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                FROM users
                WHERE user_id = ?
                FOR UPDATE
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setObject(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!(resultSet.next())) {
                    return Optional.empty();
                }

                return Optional.of(mapUser(resultSet));
            }
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public List<User> searchUsersByNameAndTag(String query) {
        String sql = """
                SELECT
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                FROM users
                WHERE LOWER(user_name) LIKE LOWER(?)
                    OR LOWER(user_tag) LIKE LOWER(?)
                ORDER BY user_name, user_tag
                LIMIT 20
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            String likeQuery = "%" + query + "%";

            statement.setString(1, likeQuery);
            statement.setString(2, likeQuery);

            try (ResultSet resultSet = statement.executeQuery()) {
                List<User> users = new ArrayList<>();

                while (resultSet.next()) {
                    users.add(mapUser(resultSet));
                }

                return users;
            }
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    @Override
    public boolean createUserIfDoesNotExist(String issuer, String subject, String userName, String userTag, String defaultSpaceId) {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("Issue cannot be null or blank");
        }

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Subject cannot be null or blank");
        }

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("User name cannot be null or blank");
        }

        if (userTag == null || userTag.isBlank()) {
            throw new IllegalArgumentException("User tag cannot be null or blank");
        }

        if (defaultSpaceId == null || defaultSpaceId.isBlank()) {
            throw new IllegalArgumentException("Default space id cannot be null or blank");
        }

        String sql = """
                INSERT INTO users (
                    user_id,
                    issuer,
                    subject,
                    user_name,
                    user_tag,
                    default_space_id
                )
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """;

        Connection connection = DataSourceUtils.getConnection(dataSource);

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            UUID userId = UUID.randomUUID();

            statement.setObject(1, userId);
            statement.setString(2, issuer);
            statement.setString(3, subject);
            statement.setString(4, userName);
            statement.setString(5, userTag);
            statement.setString(6, defaultSpaceId);

            return statement.executeUpdate() > 0;
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private User mapUser(ResultSet resultSet) {
        try {
            return new User(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("issuer"),
                    resultSet.getString("subject"),
                    resultSet.getString("user_name"),
                    resultSet.getString("user_tag"),
                    resultSet.getString("default_space_id")
            );
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        }
    }
}