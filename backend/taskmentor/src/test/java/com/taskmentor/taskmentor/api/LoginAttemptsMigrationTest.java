package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptsMigrationTest extends MigrationTest {

    @Test
    void addsAnEmptyTable_andLeavesUsersAsTheyWere() {
        migrateTo("17");
        jdbc.update("INSERT INTO " + schema + ".users (email, password) VALUES ('maya@college.edu', 'h')");
        List<Map<String, Object>> before = rows("users");

        migrateTo("18");

        assertEquals(before, rows("users"));
        assertEquals(List.of(), rows("login_attempts"));
    }

    @Test
    void keepsOneCountPerEmail_andRefusesImpossibleOnes() {
        migrateToLatest();
        insertCount("maya@college.edu", 1);

        assertRefusedBy("login_attempts_pkey", "maya@college.edu", 1);
        assertRefusedBy("login_attempts_attempts_check", "leo@college.edu", 0);
        assertRefusedBy("login_attempts_email_lowercase_check", "Leo@college.edu", 1);
        assertRefusedBy("login_attempts_email_lowercase_check", " leo@college.edu", 1);
    }

    private void assertRefusedBy(String constraint, String email, int attempts) {
        DataIntegrityViolationException refused =
                assertThrows(DataIntegrityViolationException.class, () -> insertCount(email, attempts));
        assertTrue(refused.getMessage().contains(constraint), refused.getMessage());
    }

    private void insertCount(String email, int attempts) {
        jdbc.update("INSERT INTO " + schema + ".login_attempts (email, attempts, first_attempt_at, last_attempt_at) "
                + "VALUES (?, ?, now(), now())", email, attempts);
    }

    private List<Map<String, Object>> rows(String table) {
        return jdbc.queryForList("SELECT * FROM " + schema + "." + table);
    }
}
