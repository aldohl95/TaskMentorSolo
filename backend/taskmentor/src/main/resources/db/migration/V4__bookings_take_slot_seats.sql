-- Bookings made before slots existed were test data and cannot be matched to a slot.
DELETE FROM bookings;

ALTER TABLE bookings DROP CONSTRAINT bookings_status_check;

ALTER TABLE bookings
    DROP COLUMN mentor_id,
    DROP COLUMN proposed_date,
    DROP COLUMN mentor_resp,
    DROP COLUMN updated_at,
    ALTER COLUMN task_id DROP NOT NULL,
    ALTER COLUMN created_at DROP DEFAULT,
    ALTER COLUMN created_at TYPE TIMESTAMPTZ,
    ADD COLUMN slot_id      BIGINT NOT NULL,
    ADD COLUMN cancelled_at TIMESTAMPTZ,
    ADD CONSTRAINT fk_bookings_slot FOREIGN KEY (slot_id) REFERENCES slots (slot_id),
    ADD CONSTRAINT bookings_status_check CHECK (status IN ('BOOKED', 'CANCELLED')),
    ADD CONSTRAINT bookings_cancelled_at_check CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL));

CREATE INDEX idx_bookings_slot_id ON bookings (slot_id);
CREATE UNIQUE INDEX uq_bookings_active_student_slot ON bookings (student_id, slot_id) WHERE status = 'BOOKED';
