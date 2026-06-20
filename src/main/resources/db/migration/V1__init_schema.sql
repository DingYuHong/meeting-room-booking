-- Rooms table
CREATE TABLE rooms (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL UNIQUE,
    capacity    INTEGER      NOT NULL,
    location    VARCHAR(200),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Users table
CREATE TABLE users (
    id          BIGSERIAL    PRIMARY KEY,
    username    VARCHAR(100) NOT NULL,
    email       VARCHAR(255) NOT NULL UNIQUE,
    password    VARCHAR(255) NOT NULL,
    employee_id VARCHAR(50)  UNIQUE,
    phone       VARCHAR(20),
    department  VARCHAR(100),
    role        VARCHAR(20)  NOT NULL DEFAULT 'USER',
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Reservations table
CREATE TABLE reservations (
    id               BIGSERIAL    PRIMARY KEY,
    reservation_code VARCHAR(20)  NOT NULL UNIQUE,
    room_id          BIGINT       NOT NULL REFERENCES rooms(id),
    user_id          BIGINT       NOT NULL REFERENCES users(id),
    start_time       TIMESTAMP    NOT NULL,
    end_time         TIMESTAMP    NOT NULL,
    attendee_count   INTEGER,
    meeting_purpose  VARCHAR(500),
    client_company   VARCHAR(200),
    status           VARCHAR(20)  NOT NULL DEFAULT 'PROCESSING',
    rejection_reason VARCHAR(500),
    rejection_notes  TEXT,
    reviewed_by      BIGINT       REFERENCES users(id),
    reviewed_at      TIMESTAMP,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_end_after_start CHECK (end_time > start_time)
);

CREATE INDEX idx_reservations_room_time   ON reservations(room_id, start_time, end_time);
CREATE INDEX idx_reservations_status      ON reservations(status);
CREATE INDEX idx_reservations_user        ON reservations(user_id);
CREATE INDEX idx_reservations_start_time  ON reservations(start_time);
