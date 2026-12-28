package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RemoveCollegeIdsMigrationTest extends MigrationTest {

    @Test
    void everyCollegeIdIsGone_andStudentsAndTheirHoursStay() {
        migrateTo("22");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE
                    VALUES (1, 'm@x.com', 'h'), (2, 's@x.com', 'h');
                INSERT INTO students (student_id, user_id, first_name, last_name, college_id) OVERRIDING SYSTEM VALUE
                    VALUES (1, 2, 'Ana', 'Lopez', '012345678');
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 'PROFESSIONAL', 'APPROVED', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '09:30', '2027-01-04', '2027-01-04', 30, 3, 'ONLINE', 'l', now());
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 3, 'OPEN', 'ONLINE', 'l');
                INSERT INTO attendance (attendance_id, slot_id, student_id, source, status, created_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 1, 1, 'BOOKING', 'CONFIRMED', now());
                INSERT INTO college_id_changes (student_id, old_id, new_id, reason, changed_by, changed_at)
                    VALUES (1, '112345678', '012345678', 'Typo', 1, now())""");
        List<Map<String, Object>> attendance = rows("attendance");

        migrateToLatest();

        Map<String, Object> ana = rows("students").get(0);
        assertEquals("Ana Lopez", ana.get("first_name") + " " + ana.get("last_name"));
        assertEquals(attendance, rows("attendance"));
        assertEquals(List.of(), jdbc.queryForList("SELECT table_name || '.' || column_name FROM information_schema.columns "
                + "WHERE table_schema = ? AND (column_name LIKE '%college_id%' OR table_name LIKE '%college_id%')",
                String.class, schema));
    }

    private List<Map<String, Object>> rows(String table) {
        return jdbc.queryForList("SELECT * FROM " + schema + "." + table);
    }
}
