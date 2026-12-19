package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SessionCoursesMigrationTest extends MigrationTest {

    @Test
    void sessionsPublishedBefore_stayOpenToAnyTopic_andOneOnOnesCanNeverBeLimited() {
        migrateTo("8");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES (1, 'm@x.com', 'h');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '10:00', '2027-01-04', '2027-01-04', 30, 2, 'ONLINE', 'l', now());
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 1, 'OPEN', 'ONLINE', 'l'),
                           (2, 1, 1, '2027-01-04 17:30Z', '2027-01-04 18:00Z', 2, 'OPEN', 'ONLINE', 'l')""");

        migrateToLatest();

        assertEquals(List.of(false, false),
                jdbc.queryForList("SELECT courses_only FROM " + schema + ".slots", Boolean.class));
        String limit = "UPDATE " + schema + ".slots SET courses_only = TRUE WHERE slot_id = ?";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(limit, 1));
        assertEquals(1, jdbc.update(limit, 2));
    }
}
