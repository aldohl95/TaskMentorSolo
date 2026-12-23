ALTER TABLE users ADD COLUMN email_verified_at TIMESTAMPTZ;

ALTER TABLE one_time_links
    DROP CONSTRAINT one_time_links_purpose_check,
    ADD CONSTRAINT one_time_links_purpose_check CHECK (purpose IN ('PASSWORD_RESET', 'VERIFY_EMAIL'));
