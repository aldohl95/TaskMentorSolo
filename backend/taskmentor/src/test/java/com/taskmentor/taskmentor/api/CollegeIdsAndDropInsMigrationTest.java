package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CollegeIdsAndDropInsMigrationTest extends MigrationTest {

    @Test
    void existingStudentsAndSessionsStay_andTheDatabaseGuardsTheNewRules() {
        migrateTo("10");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE
                    VALUES (1, 'm@x.com', 'h'), (2, 's@x.com', 'h'), (3, 't@x.com', 'h');
                INSERT INTO students (student_id, user_id, first_name) OVERRIDING SYSTEM VALUE
                    VALUES (1, 2, 'Ana'), (2, 3, 'Leo');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '09:30', '2027-01-04', '2027-01-04', 30, 3, 'ONLINE', 'l', now());
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 3, 'OPEN', 'ONLINE', 'l')""");
        List<Map<String, Object>> students = rows("students", "student_id");

        migrateToLatest();

        List<Map<String, Object>> migrated = rows("students", "student_id");
        for (int i = 0; i < students.size(); i++) {
            Map<String, Object> expected = new java.util.HashMap<>(students.get(i));
            expected.put("college_id", null);
            assertEquals(expected, migrated.get(i));
        }
        assertEquals(Map.of("drop_in", false), jdbc.queryForMap("SELECT drop_in FROM " + schema + ".slots"));
        String setId = "UPDATE " + schema + ".students SET college_id = ? WHERE student_id = ?";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(setId, "12345678", 1));
        assertEquals(1, jdbc.update(setId, "012345678", 1));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(setId, "012345678", 2));
        String slots = "UPDATE " + schema + ".slots SET ";
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(slots + "drop_in = TRUE, courses_only = TRUE WHERE slot_id = 1"));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(slots + "check_in_code = 'ABCDEFGH' WHERE slot_id = 1"));
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(slots + "drop_in = TRUE, check_in_code = 'ABCDEFGH' WHERE slot_id = 1"));
        assertEquals(1, jdbc.update(slots + "drop_in = TRUE, courses_only = TRUE, check_in_code = 'ABCDEFGH' WHERE slot_id = 1"));
    }

    private List<Map<String, Object>> rows(String table, String id) {
        return jdbc.queryForList("SELECT * FROM " + schema + "." + table + " ORDER BY " + id);
    }
}
