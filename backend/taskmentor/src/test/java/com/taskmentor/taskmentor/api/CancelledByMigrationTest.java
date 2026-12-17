package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CancelledByMigrationTest extends IntegrationTest {

    @Value("${spring.datasource.url}")
    private String url;
    @Value("${spring.datasource.username}")
    private String username;
    @Value("${spring.datasource.password}")
    private String password;

    @Test
    void migration_marksEarlierCancellationsAsTheStudents() {
        String schema = "mig_" + UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, username, password));
        try {
            Flyway.configure().dataSource(url, username, password).schemas(schema).target("4").load().migrate();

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

            Flyway.configure().dataSource(url, username, password).schemas(schema).load().migrate();

            Map<String, Object> bookedRow = jdbc.queryForMap("SELECT cancelled_by, cancel_reason FROM " + schema
                    + ".bookings WHERE booking_id = ?", booked);
            Map<String, Object> cancelledRow = jdbc.queryForMap("SELECT cancelled_by, cancel_reason FROM " + schema
                    + ".bookings WHERE booking_id = ?", cancelled);
            assertEquals(null, bookedRow.get("cancelled_by"));
            assertEquals("STUDENT", cancelledRow.get("cancelled_by"));
            assertEquals(null, cancelledRow.get("cancel_reason"));
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }
}
