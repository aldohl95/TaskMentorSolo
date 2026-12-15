package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Proves the V2 migration converts EXISTING data, not just an empty database.
 * Builds a throwaway schema, migrates it to V1, inserts users the old way, migrates to the latest
 * version, and checks what happened to them.
 */
class RolesMigrationTest extends IntegrationTest {

    @Value("${spring.datasource.url}")
    private String url;
    @Value("${spring.datasource.username}")
    private String username;
    @Value("${spring.datasource.password}")
    private String password;

    @Test
    void migration_turnsEveryAccountTypeIntoARoleRow_andDropsTheOldColumn() {
        String schema = "mig_" + UUID.randomUUID().toString().replace("-", "");
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(url, username, password));
        try {
            Flyway.configure().dataSource(url, username, password).schemas(schema).target("1").load().migrate();

            jdbc.update("INSERT INTO " + schema + ".users (email, password, account_type) VALUES ('s@x.com', 'h', 'STUDENT')");
            jdbc.update("INSERT INTO " + schema + ".users (email, password, account_type) VALUES ('m@x.com', 'h', 'MENTOR')");

            Flyway.configure().dataSource(url, username, password).schemas(schema).load().migrate();

            List<String> student = jdbc.queryForList("SELECT r.role FROM " + schema + ".user_roles r "
                    + "JOIN " + schema + ".users u ON u.user_id = r.user_id WHERE u.email = 's@x.com'", String.class);
            List<String> mentor = jdbc.queryForList("SELECT r.role FROM " + schema + ".user_roles r "
                    + "JOIN " + schema + ".users u ON u.user_id = r.user_id WHERE u.email = 'm@x.com'", String.class);
            assertEquals(List.of("STUDENT"), student);
            assertEquals(List.of("MENTOR"), mentor);

            Integer oldColumn = jdbc.queryForObject("SELECT count(*) FROM information_schema.columns "
                    + "WHERE table_schema = ? AND table_name = 'users' AND column_name = 'account_type'",
                    Integer.class, schema);
            assertEquals(0, oldColumn, "account_type should be gone once its data lives in user_roles");
        } finally {
            jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }
}
