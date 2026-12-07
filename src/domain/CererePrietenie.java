package domain;

import java.time.LocalDateTime;

/**
 * Represents a friendship request between two users.
 */
public class CererePrietenie extends Entity<Long> {

    private final Long fromId;
    private final Long toId;
    private StatusCerere status;
    private final LocalDateTime date;

    /**
     * Creates a friendship request.
     *
     * @param id request ID; null before database insertion
     * @param fromId sender ID
     * @param toId recipient ID
     * @param status request status
     * @param date creation date
     */
    public CererePrietenie(
            Long id,
            Long fromId,
            Long toId,
            StatusCerere status,
            LocalDateTime date) {

        super(id);
        this.fromId = fromId;
        this.toId = toId;
        this.status = status;
        this.date = date;
    }

    public Long getFromId() {
        return fromId;
    }

    public Long getToId() {
        return toId;
    }

    public StatusCerere getStatus() {
        return status;
    }

    public void setStatus(StatusCerere status) {
        this.status = status;
    }

    public LocalDateTime getDate() {
        return date;
    }

    @Override
    public String toString() {
        return "CererePrietenie{id=" + getId()
                + ", from=" + fromId
                + ", to=" + toId
                + ", status=" + status
                + ", date=" + date + "}";
    }
}
