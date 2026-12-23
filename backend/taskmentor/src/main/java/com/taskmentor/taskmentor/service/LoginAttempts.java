package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.exception.TooManyRequestsException;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
class LoginAttempts {

    private static final Logger log = LoggerFactory.getLogger(LoginAttempts.class);

    private static final int MAX = 5;
    private static final Duration PERIOD = Duration.ofMinutes(15);
    private static final Duration KEEP = Duration.ofDays(1);

    private final EntityManager entityManager;

    LoginAttempts(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional
    void countOrRefuse(String email, Instant now) {
        List<?> counted = entityManager.createNativeQuery("INSERT INTO login_attempts AS a "
                        + "(email, attempts, first_attempt_at, last_attempt_at) VALUES (:email, 1, :now, :now) "
                        + "ON CONFLICT (email) DO UPDATE SET "
                        + "attempts = CASE WHEN a.first_attempt_at > :cutoff THEN a.attempts + 1 ELSE 1 END, "
                        + "first_attempt_at = CASE WHEN a.first_attempt_at > :cutoff THEN a.first_attempt_at ELSE :now END, "
                        + "last_attempt_at = :now "
                        + "WHERE a.attempts < :max OR a.last_attempt_at <= :cutoff RETURNING attempts")
                .setParameter("email", email)
                .setParameter("now", now)
                .setParameter("cutoff", now.minus(PERIOD))
                .setParameter("max", MAX)
                .getResultList();
        if (counted.isEmpty()) {
            throw blocked(email, now);
        }
        if (((Number) counted.get(0)).intValue() == MAX) {
            log.warn("Login limit reached: refusing this email for {} minutes unless this try succeeds", PERIOD.toMinutes());
        }
    }

    @Transactional
    void clear(String email) {
        entityManager.createNativeQuery("DELETE FROM login_attempts WHERE email = :email")
                .setParameter("email", email)
                .executeUpdate();
    }

    @Transactional
    void deleteOld(Instant now) {
        entityManager.createNativeQuery("DELETE FROM login_attempts WHERE last_attempt_at < :cutoff")
                .setParameter("cutoff", now.minus(KEEP))
                .executeUpdate();
    }

    private TooManyRequestsException blocked(String email, Instant now) {
        Instant lastAttempt = (Instant) entityManager.createNativeQuery(
                        "SELECT last_attempt_at FROM login_attempts WHERE email = :email", Instant.class)
                .setParameter("email", email)
                .getSingleResult();
        long roundedUp = Duration.between(now, lastAttempt.plus(PERIOD)).plusMinutes(1).minusNanos(1).toMinutes();
        long minutes = Math.min(roundedUp, PERIOD.toMinutes());
        return new TooManyRequestsException("Too many wrong passwords for this email. Try again in "
                + minutes + (minutes == 1 ? " minute" : " minutes") + ", or reset your password.");
    }
}
