package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoveSessionsMigrationTest extends MigrationTest {

    @Test
    void existingSessionsStay_backToBackSessionsShiftTogether_andOverlapsAreStillRefused() {
        migrateTo("12");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES (1, 'm@x.com', 'h');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '10:00', '2027-01-04', '2027-01-04', 30, 3, 'ONLINE', 'l', now());
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    OVERRIDING SYSTEM VALUE VALUES
                    (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 3, 'OPEN', 'ONLINE', 'l'),
                    (2, 1, 1, '2027-01-04 17:30Z', '2027-01-04 18:00Z', 3, 'OPEN', 'ONLINE', 'l'),
                    (3, 1, 1, '2027-01-04 19:00Z', '2027-01-04 19:30Z', 3, 'OPEN', 'ONLINE', 'l')""");
        List<Map<String, Object>> before = jdbc.queryForList("SELECT * FROM " + schema + ".slots ORDER BY slot_id");

        migrateToLatest();

        List<Map<String, Object>> after = jdbc.queryForList("SELECT * FROM " + schema + ".slots ORDER BY slot_id");
        for (int i = 0; i < before.size(); i++) {
            assertNull(after.get(i).remove("moved_at"));
            assertEquals(before.get(i), after.get(i));
        }
        String shift = "UPDATE " + schema + ".slots SET starts_at = starts_at + interval '30 minutes', "
                + "ends_at = ends_at + interval '30 minutes', moved_at = now() WHERE slot_id IN (?, ?)";
        assertEquals(2, jdbc.update(shift, 1, 2));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("UPDATE " + schema + ".slots SET "
                + "starts_at = '2027-01-04 19:15Z', ends_at = '2027-01-04 19:45Z' WHERE slot_id = 1"));
    }
}
