package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "cors.allowed-origins=https://app.example.edu,https://staging.example.edu")
class AllowedOriginsApiTest extends IntegrationTest {

    private ResultActions preflightFrom(String origin) throws Exception {
        return mockMvc.perform(options("/api/mentors/directory")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "GET"));
    }

    @Test
    void browsersMayCallTheApi_onlyFromTheConfiguredOrigins() throws Exception {
        for (String allowed : new String[] {"https://app.example.edu", "https://staging.example.edu"}) {
            preflightFrom(allowed)
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", allowed));
        }
        preflightFrom("http://localhost:5173").andExpect(status().isForbidden());
        preflightFrom("https://elsewhere.example.com").andExpect(status().isForbidden());
    }
}
