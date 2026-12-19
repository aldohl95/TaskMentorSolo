ALTER TABLE slots
    ADD COLUMN courses_only BOOLEAN NOT NULL DEFAULT FALSE,
    ADD CONSTRAINT slots_courses_only_in_groups_check CHECK (NOT courses_only OR capacity > 1);

CREATE TABLE slot_courses (
    slot_id   BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    PRIMARY KEY (slot_id, course_id),
    CONSTRAINT fk_slot_courses_slot FOREIGN KEY (slot_id) REFERENCES slots (slot_id) ON DELETE CASCADE,
    CONSTRAINT fk_slot_courses_course FOREIGN KEY (course_id) REFERENCES mentor_courses (course_id) ON DELETE CASCADE
);
