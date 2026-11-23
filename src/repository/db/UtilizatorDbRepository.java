package repository.db;

import domain.User;
import exceptions.RepositoryException;

import repository.PagingRepository;

import util.paging.Page;
import util.paging.Pageable;

import validation.Validator;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL JDBC repository for users with pagination.
 */
public class UtilizatorDbRepository
        implements PagingRepository<Long, User> {

    private final Validator<User> validator;
    private final String url;
    private final String username;
    private final String password;

    /**
     * Creates the user database repository.
     *
     * @param validator user validator
     * @param url database JDBC URL
     * @param username database username
     * @param password database password
     */
    public UtilizatorDbRepository(
            Validator<User> validator,
            String url,
            String username,
            String password) {

        if (validator == null) {
            throw new IllegalArgumentException(
                    "Validator must not be null."
            );
        }

        this.validator = validator;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    /**
     * Opens a PostgreSQL connection.
     *
     * @return database connection
     * @throws SQLException if connection fails
     */
    private Connection connect() throws SQLException {
        return DriverManager.getConnection(
                url, username, password
        );
    }

    /**
     * Converts SQL errors into repository errors.
     *
     * @param operation failed operation
     * @param e original SQL exception
     * @return repository exception
     */
    private RepositoryException sqlError(
            String operation,
            SQLException e) {

        String state = e.getSQLState();
        String message;

        if (state != null && state.startsWith("08")) {
            message = "Cannot connect to PostgreSQL.";

        } else if ("23505".equals(state)) {
            message = "Duplicate database value.";

        } else if ("23503".equals(state)) {
            message = "Referenced user does not exist.";

        } else if ("23514".equals(state)) {
            message = "Database constraint violated.";

        } else {
            message = "SQL error: " + e.getMessage();
        }

        return new RepositoryException(
                operation + ": " + message, e
        );
    }

    /**
     * Binds user fields to a PreparedStatement.
     *
     * @param ps prepared statement
     * @param user user containing the values
     * @throws SQLException if parameter binding fails
     */
    private void setUserFields(
            PreparedStatement ps,
            User user) throws SQLException {

        ps.setString(1, user.getFirstName());
        ps.setString(2, user.getLastName());
        ps.setString(3, user.getCity());
        ps.setString(4, user.getEmail());

        if (user.getBirthDate() == null) {
            ps.setNull(5, Types.DATE);

        } else {
            ps.setDate(
                    5,
                    Date.valueOf(user.getBirthDate())
            );
        }
    }

    /**
     * Converts a database row into a User object.
     * Also loads the user's friend identifiers.
     *
     * @param rs current result set
     * @param connection active connection
     * @return user entity
     * @throws SQLException if reading fails
     */
    private User fromRow(
            ResultSet rs,
            Connection connection) throws SQLException {

        Date date = rs.getDate("birth_date");

        LocalDate birthDate = date == null
                ? null
                : date.toLocalDate();

        User user = new User(
                rs.getLong("id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("city"),
                rs.getString("email"),
                birthDate
        );

        String sql =
                "SELECT CASE "
                        + "WHEN id1 = ? THEN id2 "
                        + "ELSE id1 END AS friend_id "
                        + "FROM friendships "
                        + "WHERE id1 = ? OR id2 = ?";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, user.getId());
            ps.setLong(2, user.getId());
            ps.setLong(3, user.getId());

            try (ResultSet friends = ps.executeQuery()) {

                while (friends.next()) {
                    user.addFriend(
                            friends.getLong("friend_id")
                    );
                }
            }
        }

        return user;
    }

    /**
     * Saves a new user and receives its generated ID.
     *
     * @param entity user to save
     * @throws IllegalArgumentException if entity is invalid
     * @throws RepositoryException if database insertion fails
     */
    @Override
    public void save(User entity) {

        if (entity == null) {
            throw new IllegalArgumentException(
                    "User must not be null."
            );
        }

        if (entity.getId() != null) {
            throw new IllegalArgumentException(
                    "New user ID must be null. "
                            + "PostgreSQL generates it."
            );
        }

        validator.validate(entity);

        String sql =
                "INSERT INTO users "
                        + "(first_name, last_name, city, email, birth_date) "
                        + "VALUES (?, ?, ?, ?, ?)";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(
                             sql,
                             Statement.RETURN_GENERATED_KEYS
                     )) {

            setUserFields(ps, entity);

            int affectedRows = ps.executeUpdate();

            if (affectedRows != 1) {
                throw new RepositoryException(
                        "User was not inserted."
                );
            }

            try (ResultSet keys = ps.getGeneratedKeys()) {

                if (!keys.next()) {
                    throw new RepositoryException(
                            "Generated user ID was not returned."
                    );
                }

                entity.setId(keys.getLong(1));
            }

        } catch (SQLException e) {
            throw sqlError("Cannot save user", e);
        }
    }

    /**
     * Finds one user by ID.
     *
     * @param id user ID
     * @return user or empty Optional
     * @throws IllegalArgumentException if ID is null
     * @throws RepositoryException if database query fails
     */
    @Override
    public Optional<User> findOne(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID must not be null."
            );
        }

        String sql =
                "SELECT id, first_name, last_name, "
                        + "city, email, birth_date "
                        + "FROM users WHERE id = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return Optional.of(
                            fromRow(rs, connection)
                    );
                }

                return Optional.empty();
            }

        } catch (SQLException e) {
            throw sqlError("Cannot find user", e);
        }
    }

    /**
     * Returns all users.
     *
     * @return list of users
     * @throws RepositoryException if database query fails
     */
    @Override
    public List<User> findAll() {

        String sql =
                "SELECT id, first_name, last_name, "
                        + "city, email, birth_date "
                        + "FROM users ORDER BY id";

        List<User> result = new ArrayList<>();

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.add(
                        fromRow(rs, connection)
                );
            }

            return result;

        } catch (SQLException e) {
            throw sqlError("Cannot list users", e);
        }
    }

    /**
     * Deletes a user and returns the deleted entity.
     *
     * @param id user ID
     * @return deleted user or null if missing
     * @throws IllegalArgumentException if ID is null
     * @throws RepositoryException if database deletion fails
     */
    @Override
    public User delete(Long id) {

        if (id == null) {
            throw new IllegalArgumentException(
                    "User ID must not be null."
            );
        }

        String sql =
                "DELETE FROM users WHERE id = ? "
                        + "RETURNING id, first_name, last_name, "
                        + "city, email, birth_date";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                Date date = rs.getDate("birth_date");

                return new User(
                        rs.getLong("id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("city"),
                        rs.getString("email"),
                        date == null
                                ? null
                                : date.toLocalDate()
                );
            }

        } catch (SQLException e) {
            throw sqlError("Cannot delete user", e);
        }
    }

    /**
     * Updates an existing user.
     *
     * @param entity replacement user
     * @return entity if ID does not exist, otherwise null
     * @throws IllegalArgumentException if entity or ID is null
     * @throws RepositoryException if database update fails
     */
    @Override
    public User update(User entity) {

        if (entity == null || entity.getId() == null) {
            throw new IllegalArgumentException(
                    "User and ID must not be null."
            );
        }

        validator.validate(entity);

        String sql =
                "UPDATE users SET "
                        + "first_name = ?, last_name = ?, "
                        + "city = ?, email = ?, birth_date = ? "
                        + "WHERE id = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            setUserFields(ps, entity);
            ps.setLong(6, entity.getId());

            int affectedRows = ps.executeUpdate();

            return affectedRows == 0
                    ? entity
                    : null;

        } catch (SQLException e) {
            throw sqlError("Cannot update user", e);
        }
    }

    /**
     * Counts all users using the given connection.
     *
     * @param connection active database connection
     * @return total number of users
     * @throws SQLException if the query fails
     */
    private int count(Connection connection)
            throws SQLException {

        String sql = "SELECT COUNT(*) FROM users";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * Reads one page of users using SQL LIMIT and OFFSET.
     *
     * @param pageable requested page
     * @return page of users and total element count
     * @throws IllegalArgumentException if pageable is null
     * @throws RepositoryException if database query fails
     */
    @Override
    public Page<User> findAllOnPage(Pageable pageable) {

        if (pageable == null) {
            throw new IllegalArgumentException(
                    "Pageable must not be null."
            );
        }

        String sql =
                "SELECT id, first_name, last_name, "
                        + "city, email, birth_date "
                        + "FROM users "
                        + "ORDER BY id LIMIT ? OFFSET ?";

        List<User> usersOnPage = new ArrayList<>();

        try (Connection connection = connect()) {

            int total = count(connection);

            try (PreparedStatement ps =
                         connection.prepareStatement(sql)) {

                ps.setInt(
                        1,
                        pageable.getPageSize()
                );

                ps.setLong(
                        2,
                        (long) pageable.getPageSize()
                                * pageable.getPageNumber()
                );

                try (ResultSet rs = ps.executeQuery()) {

                    while (rs.next()) {
                        usersOnPage.add(
                                fromRow(rs, connection)
                        );
                    }
                }
            }

            return new Page<>(usersOnPage, total);

        } catch (SQLException e) {
            throw sqlError("Cannot paginate users", e);
        }
    }
}