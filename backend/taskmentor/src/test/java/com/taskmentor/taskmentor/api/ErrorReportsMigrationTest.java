package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ErrorReportsMigrationTest extends MigrationTest {

    @Test
    void addsAnEmptyTable() {
        migrateTo("19");

        assertEquals(List.of(), jdbc.queryForList("SELECT * FROM " + schema + ".error_reports"));
    }

    @Test
    void keepsOneRowPerProblem_andRefusesImpossibleOnes() {
        migrateToLatest();
        insertProblem("a", "CRASH", "STUDENT", 1);

        assertRefusedBy("uq_error_reports_fingerprint", "a", "CRASH", "STUDENT", 1);
        assertRefusedBy("error_reports_times_seen_check", "b", "CRASH", "STUDENT", 0);
        assertRefusedBy("error_reports_kind_check", "c", "GOSSIP", "STUDENT", 1);
        assertRefusedBy("error_reports_role_check", "d", "CRASH", "OWNER", 1);
    }

    private void assertRefusedBy(String constraint, String fingerprint, String kind, String role, int timesSeen) {
        DataIntegrityViolationException refused = assertThrows(DataIntegrityViolationException.class,
                () -> insertProblem(fingerprint, kind, role, timesSeen));
        assertTrue(refused.getMessage().contains(constraint), refused.getMessage());
    }

    private void insertProblem(String fingerprint, String kind, String role, int timesSeen) {
        jdbc.update("INSERT INTO " + schema + ".error_reports (fingerprint, kind, error_type, place, fields, positions, "
                + "version, browser, role, times_seen, first_seen_at, last_seen_at) VALUES (?, ?, 'TypeError', '/dashboard', "
                + "'', '', 'unknown', 'Chrome 143', ?, ?, now(), now())", fingerprint, kind, role, timesSeen);
    }
}
