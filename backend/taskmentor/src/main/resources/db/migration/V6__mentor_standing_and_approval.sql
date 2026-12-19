ALTER TABLE mentors
    ADD COLUMN standing        VARCHAR(20),
    ADD COLUMN major           VARCHAR(100),
    ADD COLUMN grad_year       INTEGER,
    ADD COLUMN department      VARCHAR(100),
    ADD COLUMN approval_status VARCHAR(20),
    ADD COLUMN refusal_reason  VARCHAR(500),
    ADD COLUMN submitted_at    TIMESTAMPTZ,
    ADD COLUMN reviewed_by     BIGINT,
    ADD COLUMN reviewed_at     TIMESTAMPTZ;

UPDATE mentors SET standing = 'PROFESSIONAL', approval_status = 'APPROVED', submitted_at = now();

ALTER TABLE mentors
    ALTER COLUMN standing SET NOT NULL,
    ALTER COLUMN approval_status SET NOT NULL,
    ALTER COLUMN submitted_at SET NOT NULL,
    ADD CONSTRAINT mentors_standing_check CHECK (standing IN ('STUDENT', 'PROFESSOR', 'PROFESSIONAL')),
    ADD CONSTRAINT mentors_approval_status_check CHECK (approval_status IN ('WAITING', 'APPROVED', 'REFUSED')),
    ADD CONSTRAINT mentors_refusal_reason_check CHECK ((approval_status = 'REFUSED') = (refusal_reason IS NOT NULL)),
    ADD CONSTRAINT fk_mentors_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (user_id) ON DELETE SET NULL;
