package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.enums.LinkPurpose;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class OneTimeLinksTest extends IntegrationTest {

    @Autowired
    private OneTimeLinks links;

    @Autowired
    private UserRepository users;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theDatabaseKeepsOnlyTheSecretsSha256() throws Exception {
        User maya = users.findById(register("STUDENT").userId()).orElseThrow();

        String secret = issue(maya, Instant.now());

        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM one_time_links WHERE user_id = ?", maya.getUserId());
        assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8))), row.get("secret_hash"));
        row.values().forEach(value -> assertFalse(String.valueOf(value).contains(secret), row.toString()));
    }

    @Test
    void linksAreDeleted30DaysAfterTheyExpire_andNotBefore() throws Exception {
        User maya = users.findById(register("STUDENT").userId()).orElseThrow();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Duration lifetime = LinkPurpose.PASSWORD_RESET.lifetime();
        issue(maya, now.minus(Duration.ofDays(30)).minus(lifetime).minusSeconds(1));
        issue(maya, now.minus(Duration.ofDays(30)).minus(lifetime).plusSeconds(1));

        links.deleteOld(now);

        List<Instant> left = jdbc.queryForList("SELECT expires_at FROM one_time_links WHERE user_id = ?",
                Timestamp.class, maya.getUserId()).stream().map(Timestamp::toInstant).toList();
        assertEquals(List.of(now.minus(Duration.ofDays(30)).plusSeconds(1)), left);
    }

    private String issue(User user, Instant now) {
        return transaction.execute(status -> links.issue(user, LinkPurpose.PASSWORD_RESET, now).orElseThrow());
    }
}
