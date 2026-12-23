package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

class UnverifiedAccessTest extends IntegrationTest {

    private static final Set<String> OPEN_WHILE_UNVERIFIED = Set.of(
            "POST /api/auth/register",
            "POST /api/auth/login",
            "POST /api/auth/forgot-password",
            "POST /api/auth/reset-password",
            "POST /api/auth/verify-email",
            "GET /api/auth/email-verification",
            "POST /api/auth/email-verification",
            "POST /api/error-reports",
            "GET /api/mentors/search",
            "GET /api/mentors/{mentorId}/profile",
            "GET /api/subjects/tutored");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Test
    void everyEndpoint_refusesAnUnverifiedUser_unlessItIsListedAsOpen() throws Exception {
        Session maya = registerUnverified("STUDENT");
        Set<String> open = new TreeSet<>();
        for (var endpoint : handlerMapping.getHandlerMethods().entrySet()) {
            if (!endpoint.getValue().getBeanType().getPackageName().startsWith("com.taskmentor.taskmentor")) {
                continue;
            }
            for (RequestMethod method : endpoint.getKey().getMethodsCondition().getMethods()) {
                for (String path : endpoint.getKey().getPatternValues()) {
                    if (!refusesUntilVerified(method, path, maya)) {
                        open.add(method + " " + path);
                    }
                }
            }
        }

        assertEquals(new TreeSet<>(OPEN_WHILE_UNVERIFIED), open);
    }

    private boolean refusesUntilVerified(RequestMethod method, String path, Session as) throws Exception {
        MockHttpServletResponse response = mockMvc.perform(
                request(HttpMethod.valueOf(method.name()), path.replaceAll("\\{[^}]+}", "1"))
                        .header("Authorization", "Bearer " + as.token())
                        .contentType("application/json").content("{}")).andReturn().getResponse();
        return response.getStatus() == 403
                && objectMapper.readTree(response.getContentAsString()).path("detail").asText()
                        .equals("Verify your email first");
    }
}
