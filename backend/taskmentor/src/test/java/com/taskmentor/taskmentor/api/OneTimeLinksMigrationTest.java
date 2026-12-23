package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OneTimeLinksMigrationTest extends MigrationTest {

    @Test
    void existingUsersKeepTheirRows_withNoPasswordChangeYet() {
        migrateTo("15");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES (1, 'maya@college.edu', 'h1')""");
        Map<String, Object> before = users().get(0);

        migrateToLatest();

        Map<String, Object> after = users().get(0);
        assertTrue(after.containsKey("password_changed_at"), after.keySet().toString());
        assertNull(after.remove("password_changed_at"));
        assertEquals(before, after);
    }

    @Test
    void aLinkNeedsAKnownPurpose() {
        migrateToLatest();
        jdbc.update("INSERT INTO " + schema + ".users (user_id, email, password) OVERRIDING SYSTEM VALUE "
                + "VALUES (1, 'maya@college.edu', 'h')");
        String insert = "INSERT INTO " + schema + ".one_time_links (user_id, purpose, secret_hash, created_at, expires_at) "
                + "VALUES (1, ?, ?, now(), now() + interval '1 hour')";

        jdbc.update(insert, "PASSWORD_RESET", "hash-1");
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(insert, "SOMETHING_ELSE", "hash-2"));

        assertTrue(refused.getMessage().contains("one_time_links_purpose_check"), refused.getMessage());
    }

    @Test
    void twoLinksCannotShareASecretHash() {
        migrateToLatest();
        jdbc.update("INSERT INTO " + schema + ".users (user_id, email, password) OVERRIDING SYSTEM VALUE "
                + "VALUES (1, 'maya@college.edu', 'h')");
        String insert = "INSERT INTO " + schema + ".one_time_links (user_id, purpose, secret_hash, created_at, expires_at) "
                + "VALUES (1, 'PASSWORD_RESET', 'same-hash', now(), now() + interval '1 hour')";

        jdbc.update(insert);
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(insert));

        assertTrue(refused.getMessage().contains("uq_one_time_links_secret_hash"), refused.getMessage());
    }

    private List<Map<String, Object>> users() {
        return jdbc.queryForList("SELECT * FROM " + schema + ".users ORDER BY user_id");
    }
}
