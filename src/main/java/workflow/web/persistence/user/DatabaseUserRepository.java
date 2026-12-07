package workflow.web.persistence.user;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
                SELECT user_id, issuer, subject
                FROM users
                WHERE issuer = ?
                    AND subject = ?
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
        ) {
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
        }
    }

    @Override
    public void createUserIfDoesNotExist(String issuer, String subject) {
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalArgumentException("Issue cannot be null or blank");
        }

        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Subject cannot be null or blank");
        }

        String sql = """
                INSERT INTO users (user_id, issuer, subject)
                VALUES = (?, ?, ?)
                ON CONFLICT (issuer, subject) DO NOTHING
                """;

        try (
                Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)
        ) {
            UUID userId = UUID.randomUUID();

            statement.setObject(1, userId);
            statement.setString(2, issuer);
            statement.setString(3, subject);

            statement.executeUpdate();
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        }
    }

    private User mapUser(ResultSet resultSet) {
        try {
            return new User(
                    resultSet.getObject("user_id", UUID.class),
                    resultSet.getString("issuer"),
                    resultSet.getString("subject")
            );
        } catch (SQLException sqlException) {
            throw new UserStorageException(sqlException.getMessage(), sqlException);
        }
    }
}