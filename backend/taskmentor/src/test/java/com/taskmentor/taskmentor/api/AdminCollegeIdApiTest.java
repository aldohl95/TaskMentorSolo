package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminCollegeIdApiTest extends IntegrationTest {

    private Session admin;
    private Session ana;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        ana = studentWithProfile();
    }

    private ResultActions search(Session as, String email) throws Exception {
        return doPost("/api/admin/students/search", as, Map.of("email", email));
    }

    private ResultActions changeId(long studentId, String collegeId, String reason) throws Exception {
        return doPut("/api/admin/students/" + studentId + "/college-id", admin,
                Map.of("collegeId", collegeId, "reason", reason));
    }

    @Test
    void anAdminFindsAStudent_byTheirWholeEmailOnly() throws Exception {
        String collegeId = body(doGet("/api/students/profile", ana)).get("collegeId").asText();

        search(admin, ana.email()).andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Sam"))
                .andExpect(jsonPath("$.lastName").value("Student"))
                .andExpect(jsonPath("$.collegeId").value(collegeId));
        search(admin, "  " + ana.email().toUpperCase() + " ").andExpect(status().isOk());

        for (String partial : new String[] {ana.email().substring(0, 10), ana.email().split("@")[0], "%"}) {
            search(admin, partial).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("No student has that email"));
        }
        search(admin, mentorWithProfile().session().email()).andExpect(status().isNotFound());
        search(admin, " ").andExpect(status().isBadRequest());
        search(studentWithProfile(), ana.email()).andExpect(status().isForbidden());
    }

    @Test
    void anAdminChangesTheId_withAReason_andTheChangeIsRecorded() throws Exception {
        JsonNode found = body(search(admin, ana.email()));
        String oldId = found.get("collegeId").asText();
        String newId = uniqueCollegeId();

        JsonNode changed = body(changeId(found.get("studentId").asLong(), newId, "Typo at sign-up")
                .andExpect(status().isOk()).andExpect(jsonPath("$.collegeId").value(newId)));

        JsonNode change = changed.get("changes").get(0);
        assertEquals(oldId, change.get("oldId").asText());
        assertEquals(newId, change.get("newId").asText());
        assertEquals("Typo at sign-up", change.get("reason").asText());
        assertEquals(newId, body(doGet("/api/students/profile", ana)).get("collegeId").asText());
        assertEquals(1, body(search(admin, ana.email())).get("changes").size());
    }

    @Test
    void theNewId_isNineDigits_belongsToNobodyElse_andNeedsAReason() throws Exception {
        long studentId = body(search(admin, ana.email())).get("studentId").asLong();
        String leosId = body(doGet("/api/students/profile", studentWithProfile())).get("collegeId").asText();

        changeId(studentId, "12345678", "Typo").andExpect(status().isBadRequest());
        changeId(studentId, uniqueCollegeId(), "").andExpect(status().isBadRequest());
        changeId(studentId, uniqueCollegeId(), "x".repeat(501)).andExpect(status().isBadRequest());
        changeId(studentId, leosId, "Typo").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Another student already has that college ID"));
        changeId(Long.MAX_VALUE, uniqueCollegeId(), "Typo").andExpect(status().isNotFound());
        assertEquals(0, body(search(admin, ana.email())).get("changes").size());
    }

    @Test
    void aReasonOf500Characters_isKept() throws Exception {
        long studentId = body(search(admin, ana.email())).get("studentId").asLong();

        changeId(studentId, uniqueCollegeId(), "x".repeat(500)).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes[0].reason").value("x".repeat(500)));
    }
}
