package com.taskmentor.taskmentor.api;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RolesMigrationTest extends MigrationTest {

    @Test
    void migration_turnsEveryAccountTypeIntoARoleRow_andDropsTheOldColumn() {
        migrateTo("1");

        jdbc.update("INSERT INTO " + schema + ".users (email, password, account_type) VALUES ('s@x.com', 'h', 'STUDENT')");
        jdbc.update("INSERT INTO " + schema + ".users (email, password, account_type) VALUES ('m@x.com', 'h', 'MENTOR')");

        migrateToLatest();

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
    }
}
