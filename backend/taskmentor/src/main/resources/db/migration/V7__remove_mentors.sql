ALTER TABLE mentors
    DROP CONSTRAINT mentors_approval_status_check,
    DROP CONSTRAINT mentors_refusal_reason_check,
    ADD CONSTRAINT mentors_approval_status_check CHECK (approval_status IN ('WAITING', 'APPROVED', 'REFUSED', 'REMOVED')),
    ADD CONSTRAINT mentors_refusal_reason_check
        CHECK ((approval_status IN ('REFUSED', 'REMOVED')) = (refusal_reason IS NOT NULL));

ALTER TABLE bookings
    DROP CONSTRAINT bookings_cancelled_by_check,
    ADD CONSTRAINT bookings_cancelled_by_check CHECK (cancelled_by IN ('STUDENT', 'MENTOR', 'ADMIN')),
    ADD CONSTRAINT bookings_admin_cancel_reason_check CHECK (cancelled_by IS DISTINCT FROM 'ADMIN' OR cancel_reason IS NULL);
