CREATE TABLE IF NOT EXISTS friend_requests (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    from_id BIGINT NOT NULL
    REFERENCES users(id) ON DELETE CASCADE,
    to_id BIGINT NOT NULL
    REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(20) NOT NULL
    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    date TIMESTAMP NOT NULL,
    CHECK (from_id <> to_id)
    );

CREATE UNIQUE INDEX IF NOT EXISTS unique_pending_friend_request
    ON friend_requests (
    LEAST(from_id, to_id),
    GREATEST(from_id, to_id)
    )
    WHERE status = 'PENDING';

SELECT * FROM friend_requests ORDER BY id;