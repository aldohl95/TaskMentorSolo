package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.UUID;

abstract class MigrationTest extends IntegrationTest {

    @Value("${spring.datasource.url}")
    private String url;
    @Value("${spring.datasource.username}")
    private String username;
    @Value("${spring.datasource.password}")
    private String password;

    protected String schema;
    protected JdbcTemplate jdbc;

    @BeforeEach
    void newSchema() {
        schema = "mig_" + UUID.randomUUID().toString().replace("-", "");
        jdbc = new JdbcTemplate(new DriverManagerDataSource(url, username, password));
    }

    @AfterEach
    void dropSchema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
    }

    protected void migrateTo(String version) {
        Flyway.configure().dataSource(url, username, password).schemas(schema).target(version).load().migrate();
    }

    protected void migrateToLatest() {
        migrateTo("latest");
    }
}
