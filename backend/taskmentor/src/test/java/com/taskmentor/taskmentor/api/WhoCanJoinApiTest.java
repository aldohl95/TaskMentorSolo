package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WhoCanJoinApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;

    @BeforeEach
    void anAdmin() throws Exception {
        admin = admin();
    }

    private static String outsider() {
        return "kim." + UUID.randomUUID() + "@elsewhere.org";
    }

    private ResultActions allow(String email) throws Exception {
        return doPost("/api/admin/allowed-emails", admin, Map.of("email", email));
    }

    private List<JsonNode> listed(String email) throws Exception {
        JsonNode all = body(doGet("/api/admin/allowed-emails", admin).andExpect(status().isOk()));
        return StreamSupport.stream(all.spliterator(), false).filter(row -> row.get("email").asText().equals(email)).toList();
    }

    private int count(String table, String column, String value) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Integer.class, value);
    }

    @Test
    void anAddressFromElsewhere_isToldWhatToDo_andGetsNoAccountOrEmail() throws Exception {
        for (String ending : List.of("elsewhere.org", "other.college.edu", "notcollege.edu", "college.edu.elsewhere.org")) {
            String email = "kim." + UUID.randomUUID() + "@" + ending;
            signUp(email).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.email").value("Sign up with your college email, ending in @college.edu or @example.com. "
                            + "To join with another address, email help@college.edu."));
            assertEquals(0, count("users", "email", email));
            assertEquals(0, count("email_outbox", "recipient", email));
        }
    }

    @Test
    void anApprovedAddress_canJoin_whateverCapitalsTheAdminTyped() throws Exception {
        String email = outsider();
        allow(" " + email.toUpperCase() + " ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.signedUp").value(false));

        signUp(email).andExpect(status().isCreated());

        assertEquals(List.of(true), listed(email).stream().map(row -> row.get("signedUp").asBoolean()).toList());
    }

    @Test
    void approvingTwice_keepsOneRow() throws Exception {
        String email = outsider();
        long first = body(allow(email)).get("allowedEmailId").asLong();

        allow(email).andExpect(status().isCreated()).andExpect(jsonPath("$.allowedEmailId").value(first));

        assertEquals(1, listed(email).size());
    }

    @Test
    void removingAnAddress_stopsANewSignUp_butNotAnExistingAccount() throws Exception {
        String joined = outsider();
        String waiting = outsider();
        for (String email : List.of(joined, waiting)) {
            allow(email);
        }
        signUp(joined).andExpect(status().isCreated());

        for (String email : List.of(joined, waiting)) {
            doDelete("/api/admin/allowed-emails/" + listed(email).get(0).get("allowedEmailId").asLong(), admin)
                    .andExpect(status().isNoContent());
        }

        signUp(waiting).andExpect(status().isBadRequest());
        login(joined, PASSWORD).andExpect(status().isOk());
        assertEquals(0, listed(joined).size());
    }

    @Test
    void theDatabaseRefusesCapitals_whichWouldNeverMatch() {
        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("INSERT INTO allowed_emails (email, added_at) VALUES ('Kim@Elsewhere.org', now())"));
    }
}
