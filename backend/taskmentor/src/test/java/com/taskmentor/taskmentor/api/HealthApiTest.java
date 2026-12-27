package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthContributor;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HealthApiTest extends IntegrationTest {

    @MockitoSpyBean(name = "dbHealthContributor")
    private HealthContributor database;

    @Test
    void anyoneCanSeeThatTheAppIsUp() throws Exception {
        doGet("/api/health", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        doGet("/api/health/liveness", null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void anUptimeCheckThatAsksOnlyForTheStatus_isAnswered() throws Exception {
        mockMvc.perform(head("/api/health")).andExpect(status().isOk());
        mockMvc.perform(head("/api/subjects/tutored")).andExpect(status().isUnauthorized());
    }

    @Test
    void aDatabaseFailure_isReportedWithoutDetails_andDoesNotMarkTheServerAsBroken() throws Exception {
        Health down = Health.down(new IllegalStateException("cannot reach db.internal")).build();
        doReturn(down).when((HealthIndicator) database).health();

        doGet("/api/health", admin())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(content().string(not(containsString("db"))));
        doGet("/api/health/liveness", null).andExpect(status().isOk());
    }

    @Test
    void nothingElseAboutTheServerIsExposed_evenToAnAdmin() throws Exception {
        Session admin = admin();
        for (String path : new String[] {"/api", "/api/env", "/api/beans", "/api/heapdump", "/api/loggers", "/api/metrics",
                "/api/health/db", "/actuator", "/actuator/env", "/actuator/health"}) {
            assertEquals(404, doGet(path, admin).andReturn().getResponse().getStatus(), path);
            assertEquals(401, doGet(path, null).andReturn().getResponse().getStatus(), path);
        }
    }
}
