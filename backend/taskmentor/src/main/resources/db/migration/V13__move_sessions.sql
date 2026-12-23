ALTER TABLE slots ADD COLUMN moved_at TIMESTAMPTZ;

ALTER TABLE slots DROP CONSTRAINT slots_no_mentor_overlap;
ALTER TABLE slots ADD CONSTRAINT slots_no_mentor_overlap EXCLUDE USING gist
    (mentor_id WITH =, tstzrange(starts_at, ends_at) WITH &&) WHERE (status = 'OPEN')
    DEFERRABLE INITIALLY IMMEDIATE;
