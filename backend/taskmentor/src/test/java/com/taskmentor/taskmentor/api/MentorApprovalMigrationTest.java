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

class MentorApprovalMigrationTest extends IntegrationTest {

    @Value("${spring.datasource.url}")
    private String url;
    @Value("${spring.datasource.username}")
    private String username;
    @Value("${spring.datasource.password}")
    private String password;

    @Test
    void migration_approvesExistingMentorsAsProfessionals() {
        String schema = "mig_" + UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, username, password));
        try {
            Flyway.configure().dataSource(url, username, password).schemas(schema).target("5").load().migrate();
            Long userId = jdbc.queryForObject("INSERT INTO " + schema + ".users (email, password) "
                    + "VALUES ('m@x.com', 'h') RETURNING user_id", Long.class);
            jdbc.update("INSERT INTO " + schema + ".mentors (user_id, company) VALUES (?, 'Acme')", userId);

            Flyway.configure().dataSource(url, username, password).schemas(schema).load().migrate();

            Map<String, Object> mentor = jdbc.queryForMap("SELECT standing, approval_status, company FROM " + schema
                    + ".mentors");
            assertEquals(Map.of("standing", "PROFESSIONAL", "approval_status", "APPROVED", "company", "Acme"), mentor);
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }
}
