ALTER TABLE bookings
    ADD COLUMN cancelled_by  VARCHAR(10),
    ADD COLUMN cancel_reason VARCHAR(500);

UPDATE bookings SET cancelled_by = 'STUDENT' WHERE status = 'CANCELLED';

ALTER TABLE bookings
    ADD CONSTRAINT bookings_cancelled_by_check CHECK (cancelled_by IN ('STUDENT', 'MENTOR')),
    ADD CONSTRAINT bookings_cancelled_by_set_check CHECK ((status = 'CANCELLED') = (cancelled_by IS NOT NULL)),
    ADD CONSTRAINT bookings_mentor_cancel_reason_check CHECK (cancelled_by IS DISTINCT FROM 'MENTOR' OR cancel_reason IS NOT NULL);
