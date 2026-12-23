package com.taskmentor.taskmentor.api;

import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LowercaseEmailsMigrationTest extends MigrationTest {

    @Test
    void existingEmailsBecomeTrimmedAndLowercase_andNothingElseChanges() {
        migrateTo("14");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES
                    (1, E' Maya@College.EDU\\t', 'h1'),
                    (2, 'leo@college.edu', 'h2')""");
        List<Map<String, Object>> before = users();

        migrateToLatest();

        List<Map<String, Object>> after = users();
        assertEquals("maya@college.edu", after.get(0).remove("email"));
        assertEquals("leo@college.edu", after.get(1).remove("email"));
        before.forEach(row -> row.remove("email"));
        assertEquals(before, after);
    }

    @Test
    void twoEmailsThatClashOnceLowercased_stopTheMigration_namingTheEmail() {
        migrateTo("14");
        jdbc.execute("SET search_path TO " + schema + """
                ;
                INSERT INTO users (user_id, email, password) OVERRIDING SYSTEM VALUE VALUES
                    (1, 'leo@college.edu', 'h1'),
                    (2, E'\\t LEO@college.edu\\n', 'h2')""");

        FlywayException failed = assertThrows(FlywayException.class, this::migrateToLatest);

        assertTrue(failed.getMessage().contains(
                        "Accounts clash once emails are lowercased: leo@college.edu. Reset this database."),
                failed.getMessage());
    }

    @Test
    void afterTheMigration_theDatabaseRefusesAnEmailWithCapitals() {
        migrateToLatest();
        String insert = "INSERT INTO " + schema + ".users (email, password) VALUES (?, 'h')";

        jdbc.update(insert, "ana@college.edu");
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update(insert, "Maya@college.edu"));

        assertTrue(refused.getMessage().contains("users_email_lowercase_check"), refused.getMessage());
    }

    @Test
    void afterTheMigration_theDatabaseRefusesAnEmailWithSurroundingWhitespace() {
        migrateToLatest();
        String insert = "INSERT INTO " + schema + ".users (email, password) VALUES (?, 'h')";

        for (String email : List.of(" maya@college.edu", "maya@college.edu\t", "\nmaya@college.edu\r")) {
            DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                    () -> jdbc.update(insert, email));

            assertTrue(refused.getMessage().contains("users_email_lowercase_check"), refused.getMessage());
        }
    }

    private List<Map<String, Object>> users() {
        return jdbc.queryForList("SELECT * FROM " + schema + ".users ORDER BY user_id");
    }
}
