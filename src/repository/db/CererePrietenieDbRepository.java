package repository.db;

import domain.CererePrietenie;
import domain.StatusCerere;
import exceptions.RepositoryException;
import repository.Repository;
import validation.Validator;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL JDBC repository for friendship requests.
 */
public class CererePrietenieDbRepository
        implements Repository<Long, CererePrietenie> {

    private final Validator<CererePrietenie> validator;
    private final String url;
    private final String username;
    private final String password;

    /**
     * Connection shared with PrietenieDbRepository.save() for the
     * duration of an approved-request callback on the current thread.
     */
    private static final ThreadLocal<Connection> ACTIVE_TRANSACTION =
            new ThreadLocal<>();

    /**
     * Returns the active JDBC transaction connection, if any.
     * Package-private: only JDBC repositories should use it.
     *
     * @return active connection or null
     */
    static Connection currentTransactionConnection() {
        return ACTIVE_TRANSACTION.get();
    }

    /**
     * Creates the JDBC repository.
     *
     * @param validator request validator
     * @param url JDBC URL
     * @param username database username
     * @param password database password
     */
    public CererePrietenieDbRepository(
            Validator<CererePrietenie> validator,
            String url,
            String username,
            String password) {

        if (validator == null) {
            throw new IllegalArgumentException(
                    "Validator cannot be null."
            );
        }

        this.validator = validator;
        this.url = url;
        this.username = username;
        this.password = password;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(
                url, username, password
        );
    }

    private RepositoryException sqlError(
            String operation, SQLException e) {

        String state = e.getSQLState();
        String message;

        if (state != null && state.startsWith("08")) {
            message = "Cannot connect to PostgreSQL.";
        } else if ("23505".equals(state)) {
            message = "A pending request already exists.";
        } else if ("23503".equals(state)) {
            message = "One of the users does not exist.";
        } else if ("23514".equals(state)) {
            message = "Database constraint violated.";
        } else {
            message = "SQL error: " + e.getMessage();
        }

        return new RepositoryException(
                operation + ": " + message, e
        );
    }

    private CererePrietenie fromRow(ResultSet rs)
            throws SQLException {

        return new CererePrietenie(
                rs.getLong("id"),
                rs.getLong("from_id"),
                rs.getLong("to_id"),
                StatusCerere.valueOf(rs.getString("status")),
                rs.getTimestamp("date").toLocalDateTime()
        );
    }

    private void checkId(Long id) {
        if (id == null) {
            throw new IllegalArgumentException(
                    "Request ID cannot be null."
            );
        }
    }

    /**
     * Saves a new pending request.
     *
     * @param entity request to save
     * @throws IllegalArgumentException if entity is null
     * @throws RepositoryException if insertion fails
     */
    @Override
    public void save(CererePrietenie entity) {

        if (entity == null || entity.getId() != null) {
            throw new IllegalArgumentException(
                    "New request must have a null ID."
            );
        }

        validator.validate(entity);

        String sql =
                "INSERT INTO friend_requests "
                        + "(from_id, to_id, status, date) "
                        + "VALUES (?, ?, ?, ?)";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(
                             sql, Statement.RETURN_GENERATED_KEYS
                     )) {

            ps.setLong(1, entity.getFromId());
            ps.setLong(2, entity.getToId());
            ps.setString(3, entity.getStatus().name());
            ps.setTimestamp(
                    4, Timestamp.valueOf(entity.getDate())
            );

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new RepositoryException(
                            "Request ID was not generated."
                    );
                }

                entity.setId(keys.getLong(1));
            }

        } catch (SQLException e) {
            throw sqlError("Cannot save request", e);
        }
    }

    /**
     * Finds one friendship request by ID.
     *
     * @param id request ID
     * @return matching request or empty Optional
     */
    @Override
    public Optional<CererePrietenie> findOne(Long id) {

        checkId(id);

        String sql =
                "SELECT id, from_id, to_id, status, date "
                        + "FROM friend_requests WHERE id = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(fromRow(rs))
                        : Optional.empty();
            }

        } catch (SQLException e) {
            throw sqlError("Cannot find request", e);
        }
    }

    /**
     * Returns all friendship requests.
     *
     * @return all requests
     */
    @Override
    public List<CererePrietenie> findAll() {

        String sql =
                "SELECT id, from_id, to_id, status, date "
                        + "FROM friend_requests ORDER BY id";

        List<CererePrietenie> result = new ArrayList<>();

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                result.add(fromRow(rs));
            }

            return result;

        } catch (SQLException e) {
            throw sqlError("Cannot list requests", e);
        }
    }

    /**
     * Deletes a request.
     *
     * @param id request ID
     * @return deleted request or null if missing
     */
    @Override
    public CererePrietenie delete(Long id) {

        checkId(id);

        String sql =
                "DELETE FROM friend_requests WHERE id = ? "
                        + "RETURNING id, from_id, to_id, status, date";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }

        } catch (SQLException e) {
            throw sqlError("Cannot delete request", e);
        }
    }

    /**
     * Updates the data of an existing request.
     *
     * @param entity request containing new data
     * @return entity if missing; otherwise null
     */
    @Override
    public CererePrietenie update(CererePrietenie entity) {

        if (entity == null || entity.getId() == null) {
            throw new IllegalArgumentException(
                    "Request and ID cannot be null."
            );
        }

        validator.validate(entity);

        String sql =
                "UPDATE friend_requests SET "
                        + "from_id = ?, to_id = ?, status = ?, date = ? "
                        + "WHERE id = ?";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, entity.getFromId());
            ps.setLong(2, entity.getToId());
            ps.setString(3, entity.getStatus().name());
            ps.setTimestamp(
                    4, Timestamp.valueOf(entity.getDate())
            );
            ps.setLong(5, entity.getId());

            return ps.executeUpdate() == 0 ? entity : null;

        } catch (SQLException e) {
            throw sqlError("Cannot update request", e);
        }
    }

    /**
     * Returns the requests received by one user.
     *
     * @param userId recipient ID
     * @return received requests, pending first
     */
    public List<CererePrietenie> findReceived(Long userId) {

        checkId(userId);

        String sql =
                "SELECT id, from_id, to_id, status, date "
                        + "FROM friend_requests "
                        + "WHERE to_id = ? "
                        + "ORDER BY "
                        + "CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END, "
                        + "date DESC, id DESC";

        List<CererePrietenie> result = new ArrayList<>();

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(fromRow(rs));
                }
            }

            return result;

        } catch (SQLException e) {
            throw sqlError("Cannot list received requests", e);
        }
    }

    /**
     * Checks if two users already have a pending request.
     *
     * @param first first user ID
     * @param second second user ID
     * @return true if a request is pending in either direction
     */
    public boolean existsPendingBetween(Long first, Long second) {

        checkId(first);
        checkId(second);

        String sql =
                "SELECT 1 FROM friend_requests "
                        + "WHERE status = 'PENDING' "
                        + "AND ((from_id = ? AND to_id = ?) "
                        + "OR (from_id = ? AND to_id = ?)) "
                        + "LIMIT 1";

        try (Connection connection = connect();
             PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setLong(1, first);
            ps.setLong(2, second);
            ps.setLong(3, second);
            ps.setLong(4, first);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            throw sqlError("Cannot check pending requests", e);
        }
    }

    /**
     * Atomically changes a pending request's status and, on approval,
     * invokes creation of a friendship on the same JDBC connection.
     * The supplied callback must call PrietenieDbRepository.save()
     * (the application passes this via the service).
     *
     * @param requestId request to resolve
     * @param recipientId recipient answering the request
     * @param newStatus APPROVED or REJECTED
     * @param onApproved friendship save action, required for APPROVED;
     *                   null for REJECTED
     * @return true on successful commit; false if request was not pending
     */
    public boolean resolvePending(
            Long requestId,
            Long recipientId,
            StatusCerere newStatus,
            Runnable onApproved) {

        checkId(requestId);
        checkId(recipientId);

        if (newStatus != StatusCerere.APPROVED
                && newStatus != StatusCerere.REJECTED) {
            throw new IllegalArgumentException(
                    "Status must be APPROVED or REJECTED."
            );
        }

        if (newStatus == StatusCerere.APPROVED
                && onApproved == null) {
            throw new IllegalArgumentException(
                    "Approval must provide a friendship save action."
            );
        }

        if (ACTIVE_TRANSACTION.get() != null) {
            throw new IllegalStateException(
                    "Nested request transactions are not supported."
            );
        }

        String sql =
                "UPDATE friend_requests SET status = ? "
                        + "WHERE id = ? AND to_id = ? "
                        + "AND status = 'PENDING' RETURNING id";

        try (Connection connection = connect()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement ps =
                             connection.prepareStatement(sql)) {

                    ps.setString(1, newStatus.name());
                    ps.setLong(2, requestId);
                    ps.setLong(3, recipientId);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return false;
                        }
                    }
                }

                if (newStatus == StatusCerere.APPROVED) {
                    ACTIVE_TRANSACTION.set(connection);
                    try {
                        onApproved.run();
                    } finally {
                        ACTIVE_TRANSACTION.remove();
                    }
                }

                connection.commit();
                return true;

            } catch (SQLException e) {
                rollback(connection, e);
                throw sqlError("Cannot resolve request", e);
            } catch (RuntimeException e) {
                rollback(connection, e);
                throw e;
            }

        } catch (SQLException e) {
            throw sqlError("Cannot open request transaction", e);
        }
    }

    /**
     * Rolls back a failed transaction, preserving the original failure.
     *
     * @param connection transactional connection
     * @param original original failure
     */
    private void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            original.addSuppressed(rollbackError);
        }
    }
}
