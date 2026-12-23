package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingEmailsMigrationTest extends MigrationTest {

    @Test
    void emailsFromBefore_stayAsTheyWere_withNoKeyOrLimit() {
        migrateTo("19");
        insertEmail("PENDING");
        insertEmail("SENT");

        migrateTo("20");

        List<Map<String, Object>> emails = jdbc.queryForList("SELECT about, once_key, send_until FROM " + schema + ".email_outbox");
        assertEquals(2, emails.size());
        emails.forEach(email -> assertTrue(email.values().stream().allMatch(value -> value == null), email.toString()));
    }

    @Test
    void refusesASecondEmailWithTheSameKey_andAnUnknownStatus() {
        migrateToLatest();
        insertEmail("EXPIRED");
        insertKeyed("booking/1/24h");
        insertKeyed("booking/2/24h");

        assertRefusedBy("uq_email_outbox_once_key", () -> insertKeyed("booking/1/24h"));
        assertRefusedBy("email_outbox_status_check", () -> insertEmail("LOST"));
    }

    private static void assertRefusedBy(String constraint, Runnable insert) {
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class, insert::run);
        assertTrue(refused.getMessage().contains(constraint), refused.getMessage());
    }

    private void insertEmail(String status) {
        jdbc.update("INSERT INTO " + schema + ".email_outbox (recipient, subject, body, status, next_attempt_at, created_at) "
                + "VALUES ('maya@college.edu', 'Subject', 'Body', ?, now(), now())", status);
    }

    private void insertKeyed(String key) {
        jdbc.update("INSERT INTO " + schema + ".email_outbox (recipient, subject, body, next_attempt_at, created_at, once_key) "
                + "VALUES ('maya@college.edu', 'Subject', 'Body', now(), now(), ?)", key);
    }
}
