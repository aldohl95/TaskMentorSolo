package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MentorApprovalMigrationTest extends MigrationTest {

    @Test
    void migration_approvesExistingMentorsAsProfessionals() {
        migrateTo("5");
        Long userId = jdbc.queryForObject("INSERT INTO " + schema + ".users (email, password) "
                + "VALUES ('m@x.com', 'h') RETURNING user_id", Long.class);
        jdbc.update("INSERT INTO " + schema + ".mentors (user_id, company) VALUES (?, 'Acme')", userId);

        migrateToLatest();

        Map<String, Object> mentor = jdbc.queryForMap("SELECT standing, approval_status, company FROM " + schema
                + ".mentors");
        assertEquals(Map.of("standing", "PROFESSIONAL", "approval_status", "APPROVED", "company", "Acme"), mentor);
    }
}
