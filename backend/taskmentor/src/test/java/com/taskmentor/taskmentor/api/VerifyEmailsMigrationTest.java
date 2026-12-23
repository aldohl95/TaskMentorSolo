package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VerifyEmailsMigrationTest extends MigrationTest {

    @Test
    void existingUsersStartUnverified_andKeepTheirRowsAndLinks() {
        migrateTo("16");
        insertMaya();
        insertLink("PASSWORD_RESET", "hash-1");
        Map<String, Object> userBefore = rows("users").get(0);
        List<Map<String, Object>> linksBefore = rows("one_time_links");

        migrateTo("17");

        Map<String, Object> userAfter = rows("users").get(0);
        assertTrue(userAfter.containsKey("email_verified_at"), userAfter.keySet().toString());
        assertNull(userAfter.remove("email_verified_at"));
        assertEquals(userBefore, userAfter);
        assertEquals(linksBefore, rows("one_time_links"));
    }

    @Test
    void linksCanVerifyAnEmailOrResetAPassword_andNothingElse() {
        migrateToLatest();
        insertMaya();

        insertLink("VERIFY_EMAIL", "hash-1");
        insertLink("PASSWORD_RESET", "hash-2");
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                () -> insertLink("SOMETHING_ELSE", "hash-3"));

        assertTrue(refused.getMessage().contains("one_time_links_purpose_check"), refused.getMessage());
    }

    private void insertMaya() {
        jdbc.update("INSERT INTO " + schema + ".users (user_id, email, password) OVERRIDING SYSTEM VALUE "
                + "VALUES (1, 'maya@college.edu', 'h')");
    }

    private void insertLink(String purpose, String hash) {
        jdbc.update("INSERT INTO " + schema + ".one_time_links (user_id, purpose, secret_hash, created_at, expires_at) "
                + "VALUES (1, ?, ?, now(), now() + interval '1 hour')", purpose, hash);
    }

    private List<Map<String, Object>> rows(String table) {
        return jdbc.queryForList("SELECT * FROM " + schema + "." + table);
    }
}
