CREATE TABLE login_attempts (
    email            VARCHAR(255) PRIMARY KEY,
    attempts         INTEGER      NOT NULL,
    first_attempt_at TIMESTAMPTZ  NOT NULL,
    last_attempt_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT login_attempts_attempts_check CHECK (attempts >= 1),
    CONSTRAINT login_attempts_email_lowercase_check
        CHECK (email = lower(btrim(email, E' \t\n\r\f\x0B\x1C\x1D\x1E\x1F')))
);

CREATE INDEX idx_login_attempts_last_attempt_at ON login_attempts (last_attempt_at);
