package com.taskmentor.taskmentor.auth;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Map;
import java.util.UUID;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OwnOriginApiTest extends IntegrationTest {

    private static final String NONE = null;
    private static final String[] NOT_OURS = {NONE, "null", "https://elsewhere.example.com", "http://demo.localhost:5173",
            "http://localhost"};

    private static final Map<String, Object> PROFILE = Map.of("firstName", "Mallory", "lastName", "Changed");

    @Test
    void aChangeFromAnywhereElse_isRefused_andNothingChanges() throws Exception {
        Session maya = studentWithProfile();

        for (String origin : NOT_OURS) {
            send(PUT, "/api/students/profile", origin, maya, PROFILE).andExpect(status().isForbidden());
        }
        doGet("/api/students/profile", maya).andExpect(jsonPath("$.firstName").value("Sam"));

        send(PUT, "/api/students/profile", OUR_ORIGIN, maya, PROFILE).andExpect(status().isOk());
        doGet("/api/students/profile", maya).andExpect(jsonPath("$.firstName").value("Mallory"));
    }

    @Test
    void everyKindOfChange_isRefusedTheSameWay_loggedInOrNot() throws Exception {
        Session maya = studentWithProfile();

        for (HttpMethod method : new HttpMethod[] {POST, PUT, DELETE}) {
            for (Session as : new Session[] {maya, null}) {
                send(method, "/api/tasks/1", NONE, as, Map.of()).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void signingUpLoggingInOrOutAndErrorReports_followTheSameRule() throws Exception {
        Map<String, Object> maya = Map.of("email", "origin." + UUID.randomUUID() + "@example.com",
                "password", "password123", "role", "STUDENT");

        send(POST, "/api/auth/register", NONE, null, maya).andExpect(status().isForbidden());
        send(POST, "/api/auth/register", OUR_ORIGIN, null, maya).andExpect(status().isCreated());
        send(POST, "/api/auth/login", NONE, null, maya).andExpect(status().isForbidden());
        send(POST, "/api/auth/login", OUR_ORIGIN, null, maya).andExpect(status().isOk());
        ResultActions logout = send(POST, "/api/auth/logout", NONE, null, Map.of()).andExpect(status().isForbidden());
        logout.andExpect(header().doesNotExist("Set-Cookie"));
        send(POST, "/api/error-reports", NONE, null, Map.of()).andExpect(status().isForbidden());
        send(POST, "/api/error-reports", OUR_ORIGIN, null, Map.of()).andExpect(status().isBadRequest());
    }

    @Test
    void aRefusal_saysWhy_soAWrongSettingDoesNotLookLikeAWrongPassword() throws Exception {
        send(POST, "/api/auth/login", NONE, null, Map.of("email", "maya@example.com", "password", "password123"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType("application/problem+json"))
                .andExpect(jsonPath("$.detail").value("TaskMentor can't accept changes from this address."));
    }

    @Test
    void readingNeedsNoOrigin() throws Exception {
        mockMvc.perform(get("/api/students/profile").cookie(loginCookie(studentWithProfile())))
                .andExpect(status().isOk());
    }

    private ResultActions send(HttpMethod method, String url, String origin, Session as, Object body) throws Exception {
        MockHttpServletRequestBuilder request = request(method, url).contentType("application/json").content(json(body));
        if (origin != null) {
            request.header("Origin", origin);
        }
        if (as != null) {
            request.cookie(loginCookie(as));
        }
        return mockMvc.perform(request);
    }
}
