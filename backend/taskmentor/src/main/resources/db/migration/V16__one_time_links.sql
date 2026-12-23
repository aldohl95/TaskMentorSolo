ALTER TABLE users ADD COLUMN password_changed_at TIMESTAMPTZ;

CREATE TABLE one_time_links (
    link_id     BIGSERIAL    PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    purpose     VARCHAR(20)  NOT NULL,
    secret_hash VARCHAR(64)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    expires_at  TIMESTAMPTZ  NOT NULL,
    used_at     TIMESTAMPTZ,
    CONSTRAINT fk_one_time_links_user FOREIGN KEY (user_id) REFERENCES users (user_id) ON DELETE CASCADE,
    CONSTRAINT one_time_links_purpose_check CHECK (purpose IN ('PASSWORD_RESET')),
    CONSTRAINT uq_one_time_links_secret_hash UNIQUE (secret_hash)
);

CREATE INDEX idx_one_time_links_user_purpose ON one_time_links (user_id, purpose, created_at);
CREATE INDEX idx_one_time_links_expires_at ON one_time_links (expires_at);
