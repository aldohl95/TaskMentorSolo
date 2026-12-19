package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RemoveMentorMigrationTest extends MigrationTest {

    @Test
    void migration_keepsWhatWasDecidedBefore_andNeverStoresAReasonOnAnAdminsCancellation() {
        migrateTo("6");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE
                    VALUES (1, 's@x.com', 'h'), (2, 'm@x.com', 'h'), (3, 'r@x.com', 'h');
                INSERT INTO students (student_id, user_id) OVERRIDING SYSTEM VALUE VALUES (1, 1);
                INSERT INTO mentors (mentor_id, user_id, standing, approval_status, refusal_reason, submitted_at)
                    OVERRIDING SYSTEM VALUE VALUES (1, 2, 'PROFESSIONAL', 'APPROVED', NULL, now()),
                                                   (2, 3, 'PROFESSIONAL', 'REFUSED', 'Who are you?', now());
                INSERT INTO availability_rules (rule_id, mentor_id, day_of_week, start_time, end_time, start_date,
                        end_date, slot_minutes, capacity, mode, meeting_link, created_at) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 'MONDAY', '09:00', '09:30', '2027-01-04', '2027-01-04', 30, 2, 'ONLINE', 'l', now());
                INSERT INTO slots (slot_id, rule_id, mentor_id, starts_at, ends_at, capacity, booked_count, status, mode,
                        meeting_link) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, '2027-01-04 17:00Z', '2027-01-04 17:30Z', 2, 1, 'OPEN', 'ONLINE', 'l');
                INSERT INTO bookings (booking_id, student_id, slot_id, status, created_at, cancelled_at, cancelled_by,
                        cancel_reason) OVERRIDING SYSTEM VALUE
                    VALUES (1, 1, 1, 'CANCELLED', now(), now(), 'STUDENT', NULL),
                           (2, 1, 1, 'CANCELLED', now(), now(), 'MENTOR', 'I am ill'),
                           (3, 1, 1, 'BOOKED', now(), NULL, NULL, NULL)""");
        List<Map<String, Object>> bookings = rows("bookings", "booking_id");
        List<Map<String, Object>> mentors = rows("mentors", "mentor_id");

        migrateToLatest();

        assertEquals(bookings, rows("bookings", "booking_id"));
        assertEquals(mentors, rows("mentors", "mentor_id"));
        String cancelByAdmin = "UPDATE " + schema + ".bookings SET status = 'CANCELLED', cancelled_at = now(), "
                + "cancelled_by = 'ADMIN', cancel_reason = ? WHERE booking_id = 3";
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(cancelByAdmin, "A complaint"));
        assertEquals(1, jdbc.update(cancelByAdmin, (Object) null));
    }

    private List<Map<String, Object>> rows(String table, String id) {
        return jdbc.queryForList("SELECT * FROM " + schema + "." + table + " ORDER BY " + id);
    }
}
