package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Slice 2a-1: a user has a SET of roles, stored in {@code user_roles(user_id, role)}.
 * The tests grant roles with plain SQL because the upgrade-request workflow does not exist yet.
 */
class RolesApiTest extends IntegrationTest {

    private static final Map<String, Object> STUDENT_PROFILE = Map.of("firstName", "Sam", "lastName", "Student");
    private static final Map<String, Object> MENTOR_PROFILE =
            Map.of("firstName", "Mia", "lastName", "Mentor", "roleTitle", "Engineer", "company", "Acme");

    @Autowired
    private JdbcTemplate jdbc;

    private void grant(Session user, String role) {
        jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, ?)", user.userId(), role);
    }

    private int roleRows(long userId) {
        return jdbc.queryForObject("SELECT count(*) FROM user_roles WHERE user_id = ?", Integer.class, userId);
    }

    @Test
    void register_returnsTheRolesAsAnArray() throws Exception {
        Session student = register("STUDENT");
        Session mentor = register("MENTOR");

        // Register response: look the roles up through login, which must agree.
        doPost("/api/auth/login", null, Map.of("email", student.email(), "password", "password123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"));
        doPost("/api/auth/login", null, Map.of("email", mentor.email(), "password", "password123"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("MENTOR"));
    }

    @Test
    void register_responseAlsoCarriesTheRolesArray() throws Exception {
        String email = "roles." + java.util.UUID.randomUUID() + "@example.com";
        doPost("/api/auth/register", null, Map.of("email", email, "password", "password123", "role", "student"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"));
    }

    @Test
    void registeringStoresExactlyOneRoleRow() throws Exception {
        Session student = register("STUDENT");
        assertEquals(1, roleRows(student.userId()));
    }

    @Test
    void userWithBothRoles_canUseStudentAndMentorEndpoints() throws Exception {
        Session user = register("STUDENT");
        grant(user, "MENTOR");

        doPut("/api/students/profile", user, STUDENT_PROFILE).andExpect(status().isCreated());
        doPut("/api/mentors/profile", user, MENTOR_PROFILE).andExpect(status().isCreated());

        doPost("/api/auth/login", null, Map.of("email", user.email(), "password", "password123"))
                .andExpect(jsonPath("$.roles.length()").value(2));
    }

    @Test
    void roleGrantedAfterLogin_appliesToTheSameToken() throws Exception {
        Session user = register("STUDENT");
        doPut("/api/mentors/profile", user, MENTOR_PROFILE).andExpect(status().isForbidden());

        grant(user, "MENTOR");

        doPut("/api/mentors/profile", user, MENTOR_PROFILE).andExpect(status().isCreated());
    }

    @Test
    void roleRemovedAfterLogin_appliesToTheSameToken() throws Exception {
        Session mentor = register("MENTOR");
        doPut("/api/mentors/profile", mentor, MENTOR_PROFILE).andExpect(status().isCreated());

        jdbc.update("DELETE FROM user_roles WHERE user_id = ? AND role = 'MENTOR'", mentor.userId());

        doPut("/api/mentors/profile", mentor, MENTOR_PROFILE).andExpect(status().isForbidden());
    }

    @Test
    void login_reportsTheHighestRoleInTheSingleRoleField() throws Exception {
        Session user = register("STUDENT");
        Map<String, String> credentials = Map.of("email", user.email(), "password", "password123");
        doPost("/api/auth/login", null, credentials).andExpect(jsonPath("$.role").value("STUDENT"));

        grant(user, "MENTOR");
        doPost("/api/auth/login", null, credentials).andExpect(jsonPath("$.role").value("MENTOR"));

        grant(user, "ADMIN");
        doPost("/api/auth/login", null, credentials).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void login_withNoRolesLeft_stillSucceeds() throws Exception {
        Session user = register("STUDENT");
        jdbc.update("DELETE FROM user_roles WHERE user_id = ?", user.userId());

        doPost("/api/auth/login", null, Map.of("email", user.email(), "password", "password123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(0));
    }

    @Test
    void database_rejectsADuplicateRole() throws Exception {
        Session user = register("STUDENT");
        assertThrows(DataIntegrityViolationException.class, () -> grant(user, "STUDENT"));
    }

    @Test
    void database_rejectsAnUnknownRole() throws Exception {
        Session user = register("STUDENT");
        assertThrows(DataIntegrityViolationException.class, () -> grant(user, "WIZARD"));
    }

    @Test
    void database_acceptsAdmin() throws Exception {
        Session user = register("STUDENT");
        grant(user, "ADMIN");
        assertEquals(2, roleRows(user.userId()));
    }

    @Test
    void database_rejectsARoleForAUserThatDoesNotExist() {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'STUDENT')", 987_654_321L));
    }

    @Test
    void deletingAUser_deletesTheirRoles() throws Exception {
        Session user = register("STUDENT");
        grant(user, "MENTOR");
        assertEquals(2, roleRows(user.userId()));

        jdbc.update("DELETE FROM users WHERE user_id = ?", user.userId());

        assertEquals(0, roleRows(user.userId()));
    }
}
