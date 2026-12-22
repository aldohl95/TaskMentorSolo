package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HoursMigrationTest extends MigrationTest {

    @Test
    void existingCheckInsStay_andTheDatabaseGuardsTheHoursRules() {
        migrateTo("11");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE
                    VALUES (1, 'm@x.com', 'h'), (2, 's@x.com', 'h');
                INSERT INTO students (student_id, user_id, first_name, college_id) OVERRIDING SYSTEM VALUE
                    VALUES (1, 2, 'Ana', '012345678');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at, drop_in) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '09:30', '2027-01-04', '2027-01-04', 30, 3, 'ONLINE', 'l', now(), TRUE);
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link,
                        drop_in, courses_only, check_in_code) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 3, 'OPEN', 'ONLINE', 'l', TRUE, TRUE,
                        'ABCDEFGH');
                INSERT INTO attendance (attendance_id, slot_id, student_id, source, status, created_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 1, 'CHECK_IN', 'CONFIRMED', now())""");
        List<Map<String, Object>> attendance = jdbc.queryForList("SELECT * FROM " + schema + ".attendance");

        migrateToLatest();

        assertEquals(attendance, jdbc.queryForList("SELECT * FROM " + schema + ".attendance"));
        String log = "INSERT INTO " + schema + ".hour_logs (slot_id, minutes, walk_ins, status, reason, logged_by, "
                + "logged_at) VALUES (1, ?, ?, ?, ?, 1, now())";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 0, 0, "LOGGED", null));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 30, -1, "LOGGED", null));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 30, 0, "REJECTED", null));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 30, 0, "LOGGED", "No"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 30, 0, "WAITING", null));
        assertEquals(1, jdbc.update(log, 30, 2, "LOGGED", null));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(log, 30, 0, "LOGGED", null));

        String change = "INSERT INTO " + schema + ".hour_log_changes (hour_log_id, kind, changed_by, changed_at) "
                + "SELECT hour_log_id, ?, 1, now() FROM " + schema + ".hour_logs";
        assertEquals(1, jdbc.update(change, "LOGGED"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(change, "SOMETHING"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("DELETE FROM " + schema + ".slots"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("DELETE FROM " + schema + ".hour_logs"));

        String idChange = "INSERT INTO " + schema + ".college_id_changes (student_id, old_id, new_id, reason, "
                + "changed_by, changed_at) VALUES (1, '012345678', ?, ?, 1, now())";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(idChange, "12345678", "Typo"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(idChange, "112345678", ""));
        assertEquals(1, jdbc.update(idChange, "112345678", "Typo"));
    }
}
