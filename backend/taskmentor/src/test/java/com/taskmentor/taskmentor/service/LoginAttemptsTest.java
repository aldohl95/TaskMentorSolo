package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoginAttemptsTest extends IntegrationTest {

    @Autowired
    private LoginAttempts attempts;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void countsAreDeletedADayAfterTheirLastTry_andNotBefore() {
        Instant now = Instant.now();
        Instant aDayAgo = now.minus(Duration.ofDays(1));
        String old = UUID.randomUUID() + "@example.com";
        String recent = UUID.randomUUID() + "@example.com";
        attempts.countOrRefuse(old, aDayAgo.minusSeconds(1));
        attempts.countOrRefuse(recent, aDayAgo.minusSeconds(1));
        attempts.countOrRefuse(recent, aDayAgo.plusSeconds(1));

        attempts.deleteOld(now);

        assertEquals(List.of(recent), jdbc.queryForList(
                "SELECT email FROM login_attempts WHERE email IN (?, ?)", String.class, old, recent));
    }
}
