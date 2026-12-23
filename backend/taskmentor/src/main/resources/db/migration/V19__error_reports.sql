CREATE TABLE error_reports (
    report_id     BIGSERIAL    PRIMARY KEY,
    fingerprint   VARCHAR(64)  NOT NULL,
    kind          VARCHAR(20)  NOT NULL,
    error_type    VARCHAR(60)  NOT NULL,
    place         VARCHAR(200) NOT NULL,
    status        INTEGER,
    fields        TEXT         NOT NULL,
    positions     TEXT         NOT NULL,
    version       VARCHAR(40)  NOT NULL,
    browser       VARCHAR(20)  NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    times_seen    INTEGER      NOT NULL,
    first_seen_at TIMESTAMPTZ  NOT NULL,
    last_seen_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_error_reports_fingerprint UNIQUE (fingerprint),
    CONSTRAINT error_reports_kind_check CHECK (kind IN ('CRASH', 'UNCAUGHT', 'WRONG_REPLY', 'SERVER_ERROR')),
    CONSTRAINT error_reports_role_check CHECK (role IN ('STUDENT', 'MENTOR', 'ADMIN', 'SIGNED_OUT')),
    CONSTRAINT error_reports_times_seen_check CHECK (times_seen >= 1)
);

CREATE INDEX idx_error_reports_first_seen_at ON error_reports (first_seen_at);
CREATE INDEX idx_error_reports_last_seen_at ON error_reports (last_seen_at);
