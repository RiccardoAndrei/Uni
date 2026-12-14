
package repository.db;

import domain.Friendship;
import domain.Tuple;
import domain.User;

import exceptions.RepositoryException;

import repository.Repository;

import util.paging.Page;
import util.paging.Pageable;

import validation.Validator;

import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL JDBC repository for friendships.
 * Supports paginated retrieval of a user's friends.
 */
public class PrietenieDbRepository
        implements Repository<Tuple<Long, Long>, Friendship> {

    private final Validator<Friendship> validator;
    private final String url;
    private final String username;
    private final String password;

    /**
     * Creates the friendship database repository.
     *
     * @param validator friendship validator
     * @param url JDBC URL
     * @param username database username
     * @param password database password
     */
    public PrietenieDbRepository(
            Validator<Friendship> validator,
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
     * Converts SQL errors into repository exceptions.
     *
     * @param operation failed operation
     * @param e SQL exception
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
            message = "Friendship already exists.";

        } else if ("23503".equals(state)) {
            message = "Referenced user does not exist.";

        } else if ("23514".equals(state)) {
            message = "Invalid friendship constraint.";

        } else {
            message = "SQL error: " + e.getMessage();
        }

        return new RepositoryException(
                operation + ": " + message, e
        );
    }

    /**
     * Checks a friendship identifier.
     *
     * @param id composite identifier
     */
    private void checkId(Tuple<Long, Long> id) {
        if (id == null
                || id.getFirst() == null
                || id.getSecond() == null) {

            throw new IllegalArgumentException(
                    "Friendship ID must not be null."
            );
        }
    }

    /**
     * Converts the current result row into a friendship.
     *
     * @param rs current result set
     * @return friendship entity
     * @throws SQLException if reading fails
     */
    private Friendship fromRow(ResultSet rs)
            throws SQLException {

        Timestamp date =
                rs.getTimestamp("friends_from");

        return new Friendship(
                rs.getLong("id1"),
                rs.getLong("id2"),
                date.toLocalDateTime()
        );
    }

    /**
     * Saves a new friendship. When called from request approval, the
     * friendship uses that request's transaction connection, so both
     * changes are committed or rolled back together.
     *
     * @param entity friendship to save
     * @throws IllegalArgumentException if entity is null
     * @throws RepositoryException if insertion fails
     */
    @Override
    public void save(Friendship entity) {

        if (entity == null) {
            throw new IllegalArgumentException(
                    "Friendship must not be null."
            );
        }

        validator.validate(entity);

        Connection transactionConnection =
                CererePrietenieDbRepository.currentTransactionConnection();

        if (transactionConnection != null) {
            // Do not close this connection: the request repository
            // owns the surrounding transaction and its commit/rollback.
            try {
                insertFriendship(transactionConnection, entity);
            } catch (SQLException e) {
                throw sqlError("Cannot save friendship", e);
            }
            return;
        }

        try (Connection connection = connect()) {
            insertFriendship(connection, entity);
        } catch (SQLException e) {
            throw sqlError("Cannot save friendship", e);
        }
    }

    /**
     * Performs the insert on the supplied connection without closing it.
     *
     * @param connection active connection
     * @param entity friendship to persist
     * @throws SQLException if insertion fails
     */
    private void insertFriendship(
            Connection connection,
            Friendship entity) throws SQLException {

        String sql =
                "INSERT INTO friendships "
                        + "(id1, id2, friends_from) VALUES (?, ?, ?)";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, entity.getUserId1());
            ps.setLong(2, entity.getUserId2());
            ps.setTimestamp(3, Timestamp.valueOf(
                    entity.getFriendshipDate()
            ));
            ps.executeUpdate();
        }
    }

    /**
     * Finds one friendship.
     *
     * @param id friendship identifier
     * @return friendship or empty Optional
     * @throws IllegalArgumentException if id is null
     * @throws RepositoryException if query fails
     */
    @Override
    public Optional<Friendship> findOne(
            Tuple<Long, Long> id) {

        checkId(id);

        String sql =
                "SELECT id1, id2, friends_from "
                        + "FROM friendships "
                        + "WHERE id1 = ? AND id2 = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id.getFirst());
            ps.setLong(2, id.getSecond());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return Optional.of(fromRow(rs));
                }

                return Optional.empty();
            }

        } catch (SQLException e) {
            throw sqlError("Cannot find friendship", e);
        }
    }

    /**
     * Returns all friendships.
     *
     * @return friendship list
     * @throws RepositoryException if query fails
     */
    @Override
    public List<Friendship> findAll() {

        String sql =
                "SELECT id1, id2, friends_from "
                        + "FROM friendships ORDER BY id1, id2";

        List<Friendship> result = new ArrayList<>();

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.add(fromRow(rs));
            }

            return result;

        } catch (SQLException e) {
            throw sqlError("Cannot list friendships", e);
        }
    }

    /**
     * Deletes a friendship.
     *
     * @param id friendship identifier
     * @return deleted friendship or null if missing
     * @throws IllegalArgumentException if id is null
     * @throws RepositoryException if deletion fails
     */
    @Override
    public Friendship delete(Tuple<Long, Long> id) {

        checkId(id);

        String sql =
                "DELETE FROM friendships "
                        + "WHERE id1 = ? AND id2 = ? "
                        + "RETURNING id1, id2, friends_from";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id.getFirst());
            ps.setLong(2, id.getSecond());

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next()
                        ? fromRow(rs)
                        : null;
            }

        } catch (SQLException e) {
            throw sqlError("Cannot delete friendship", e);
        }
    }

    /**
     * Updates an existing friendship.
     *
     * @param entity replacement friendship
     * @return entity if missing, otherwise null
     * @throws IllegalArgumentException if entity or ID is null
     * @throws RepositoryException if update fails
     */
    @Override
    public Friendship update(Friendship entity) {

        if (entity == null || entity.getId() == null) {
            throw new IllegalArgumentException(
                    "Friendship and ID must not be null."
            );
        }

        validator.validate(entity);

        String sql =
                "UPDATE friendships "
                        + "SET friends_from = ? "
                        + "WHERE id1 = ? AND id2 = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setTimestamp(
                    1,
                    Timestamp.valueOf(
                            entity.getFriendshipDate()
                    )
            );

            ps.setLong(2, entity.getUserId1());
            ps.setLong(3, entity.getUserId2());

            int affectedRows = ps.executeUpdate();

            return affectedRows == 0
                    ? entity
                    : null;

        } catch (SQLException e) {
            throw sqlError("Cannot update friendship", e);
        }
    }

    /**
     * Retrieves one page of friends using a single SQL query.
     * Pagination and counting happen in PostgreSQL.
     *
     * @param userId user whose friends are requested
     * @param pageable page request
     * @return page of users and total friend count
     * @throws IllegalArgumentException if an argument is null
     * @throws RepositoryException if database query fails
     */
    public Page<User> findFriendsOnPage(
            Long userId,
            Pageable pageable) {

        if (userId == null || pageable == null) {
            throw new IllegalArgumentException(
                    "User ID and Pageable must not be null."
            );
        }

        String sql =
                "WITH all_friends AS ("
                        + "SELECT u.id, u.first_name, u.last_name, "
                        + "u.city, u.email, u.birth_date "
                        + "FROM friendships f "
                        + "JOIN users u ON u.id = "
                        + "CASE WHEN f.id1 = ? THEN f.id2 ELSE f.id1 END "
                        + "WHERE f.id1 = ? OR f.id2 = ?"
                        + ") "
                        + "SELECT page.id, page.first_name, page.last_name, "
                        + "page.city, page.email, page.birth_date, "
                        + "totals.total_count "
                        + "FROM ("
                        + "SELECT COUNT(*) AS total_count "
                        + "FROM all_friends"
                        + ") totals "
                        + "LEFT JOIN LATERAL ("
                        + "SELECT * FROM all_friends "
                        + "ORDER BY id LIMIT ? OFFSET ?"
                        + ") page ON TRUE";

        List<User> friends = new ArrayList<>();
        int total = 0;

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);

            ps.setInt(
                    4,
                    pageable.getPageSize()
            );

            ps.setLong(
                    5,
                    (long) pageable.getPageSize()
                            * pageable.getPageNumber()
            );

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    total = rs.getInt("total_count");

                    if (rs.getObject("id") == null) {
                        continue;
                    }

                    Date date = rs.getDate("birth_date");

                    User friend = new User(
                            rs.getLong("id"),
                            rs.getString("first_name"),
                            rs.getString("last_name"),
                            rs.getString("city"),
                            rs.getString("email"),
                            date == null
                                    ? null
                                    : date.toLocalDate()
                    );

                    friends.add(friend);
                }
            }

            return new Page<>(friends, total);

        } catch (SQLException e) {
            throw sqlError("Cannot paginate friends", e);
        }
    }
}

