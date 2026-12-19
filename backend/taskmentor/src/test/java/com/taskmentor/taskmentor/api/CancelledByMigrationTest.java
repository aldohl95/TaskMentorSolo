package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CancelledByMigrationTest extends MigrationTest {

    @Test
    void migration_marksEarlierCancellationsAsTheStudents() {
        migrateTo("4");

        Long studentUser = jdbc.queryForObject("INSERT INTO " + schema + ".users (email, password) "
                + "VALUES ('s@x.com', 'h') RETURNING user_id", Long.class);
        Long mentorUser = jdbc.queryForObject("INSERT INTO " + schema + ".users (email, password) "
                + "VALUES ('m@x.com', 'h') RETURNING user_id", Long.class);
        Long studentId = jdbc.queryForObject("INSERT INTO " + schema + ".students (user_id) VALUES (?) "
                + "RETURNING student_id", Long.class, studentUser);
        Long mentorId = jdbc.queryForObject("INSERT INTO " + schema + ".mentors (user_id) VALUES (?) "
                + "RETURNING mentor_id", Long.class, mentorUser);
        Long ruleId = jdbc.queryForObject("INSERT INTO " + schema + ".availability_rules (mentor_id, day_of_week, "
                + "start_time, end_time, start_date, end_date, slot_minutes, capacity, mode, meeting_link, created_at) "
                + "VALUES (?, 'MONDAY', '09:00', '10:00', '2027-01-04', '2027-01-04', 30, 2, 'ONLINE', 'l', now()) "
                + "RETURNING rule_id", Long.class, mentorId);
        Long slotId = jdbc.queryForObject("INSERT INTO " + schema + ".slots (rule_id, mentor_id, starts_at, ends_at, "
                + "capacity, booked_count, status, mode, meeting_link) VALUES (?, ?, '2027-01-04 17:00Z', "
                + "'2027-01-04 17:30Z', 2, 1, 'OPEN', 'ONLINE', 'l') RETURNING slot_id", Long.class, ruleId, mentorId);
        Long slot2Id = jdbc.queryForObject("INSERT INTO " + schema + ".slots (rule_id, mentor_id, starts_at, ends_at, "
                + "capacity, status, mode, meeting_link) VALUES (?, ?, '2027-01-04 17:30Z', '2027-01-04 18:00Z', "
                + "2, 'OPEN', 'ONLINE', 'l') RETURNING slot_id", Long.class, ruleId, mentorId);
        Long booked = jdbc.queryForObject("INSERT INTO " + schema + ".bookings (student_id, slot_id, status, "
                + "created_at) VALUES (?, ?, 'BOOKED', now()) RETURNING booking_id", Long.class, studentId, slotId);
        Long cancelled = jdbc.queryForObject("INSERT INTO " + schema + ".bookings (student_id, slot_id, status, "
                + "created_at, cancelled_at) VALUES (?, ?, 'CANCELLED', now(), now()) RETURNING booking_id",
                Long.class, studentId, slot2Id);

        migrateToLatest();

        Map<String, Object> bookedRow = jdbc.queryForMap("SELECT cancelled_by, cancel_reason FROM " + schema
                + ".bookings WHERE booking_id = ?", booked);
        Map<String, Object> cancelledRow = jdbc.queryForMap("SELECT cancelled_by, cancel_reason FROM " + schema
                + ".bookings WHERE booking_id = ?", cancelled);
        assertEquals(null, bookedRow.get("cancelled_by"));
        assertEquals("STUDENT", cancelledRow.get("cancelled_by"));
        assertEquals(null, cancelledRow.get("cancel_reason"));
    }
}
