ALTER TABLE email_outbox
    ADD COLUMN about      VARCHAR(50),
    ADD COLUMN once_key   VARCHAR(100),
    ADD COLUMN send_until TIMESTAMPTZ,
    DROP CONSTRAINT email_outbox_status_check,
    ADD CONSTRAINT email_outbox_status_check CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'EXPIRED')),
    ADD CONSTRAINT uq_email_outbox_once_key UNIQUE (once_key);

CREATE INDEX idx_email_outbox_unsent_about ON email_outbox (about) WHERE status = 'PENDING';
CREATE INDEX idx_slots_open_starts_at      ON slots (starts_at) WHERE status = 'OPEN';
