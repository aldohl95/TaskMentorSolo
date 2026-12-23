package com.taskmentor.taskmentor.auth;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "cors.allowed-origins=https://app.example.edu/")
class OwnOriginSettingApiTest extends IntegrationTest {

    @Test
    void aSlashAtTheEndOfTheSetting_doesNotRefuseOurOwnPage() throws Exception {
        mockMvc.perform(post("/api/auth/logout").header("Origin", "https://app.example.edu"))
                .andExpect(status().isNoContent());
    }
}
