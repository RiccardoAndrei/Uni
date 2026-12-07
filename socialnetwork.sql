CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name VARCHAR(255) NOT NULL,
    last_name VARCHAR(255) NOT NULL,
    city VARCHAR(150),
    email VARCHAR(254),
    birth_date DATE
);

CREATE TABLE friendships (
    id1 BIGINT NOT NULL,
    id2 BIGINT NOT NULL,
    friends_from TIMESTAMP NOT NULL,

    PRIMARY KEY (id1, id2),

    CONSTRAINT fk_user1
        FOREIGN KEY (id1)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_user2
        FOREIGN KEY (id2)
        REFERENCES users(id)
        ON DELETE CASCADE,

    CONSTRAINT check_friendship_order
        CHECK (id1 < id2)
);

SELECT * FROM users

SELECT * FROM friendships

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