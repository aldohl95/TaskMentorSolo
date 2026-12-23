package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.EmailSender;
import com.taskmentor.taskmentor.enums.EmailStatus;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

@Component
public class EmailOutbox {

    private static final Logger log = LoggerFactory.getLogger(EmailOutbox.class);

    private static final Duration KEEP_SENT = Duration.ofDays(30);

    private static final List<Duration> RETRY_WAITS = List.of(Duration.ofMinutes(5), Duration.ofMinutes(30),
            Duration.ofHours(2), Duration.ofHours(6), Duration.ofHours(15));

    public record Delivery(String about, String onceKey, Instant sendUntil) {
    }

    private static final Delivery NO_LIMITS = new Delivery(null, null, null);

    private record Queued(long id, int attempts, Email email, Instant sendUntil) {
    }

    private final EntityManager entityManager;
    private final EmailSender sender;
    private final TransactionTemplate eachEmail;

    public EmailOutbox(EntityManager entityManager, EmailSender sender, PlatformTransactionManager transactions) {
        this.entityManager = entityManager;
        this.sender = sender;
        this.eachEmail = new TransactionTemplate(transactions);
        this.eachEmail.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(Email email, Instant now) {
        add(email, NO_LIMITS, now);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(Email email, Delivery delivery, Instant now) {
        if (delivery.onceKey() != null) {
            freeKeyOfUnsentEmailPastItsLimit(delivery.onceKey(), now);
        }
        entityManager.createNativeQuery("INSERT INTO email_outbox (recipient, subject, body, status, next_attempt_at, "
                        + "created_at, about, once_key, send_until) VALUES (:to, :subject, :body, :pending, :now, :now, "
                        + ":about, :onceKey, CAST(:sendUntil AS timestamptz)) ON CONFLICT (once_key) DO NOTHING")
                .setParameter("to", email.to())
                .setParameter("subject", email.subject())
                .setParameter("body", email.body())
                .setParameter("pending", EmailStatus.PENDING.name())
                .setParameter("now", now)
                .setParameter("about", delivery.about())
                .setParameter("onceKey", delivery.onceKey())
                .setParameter("sendUntil", delivery.sendUntil())
                .executeUpdate();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void removeUnsent(Collection<String> about) {
        if (about.isEmpty()) {
            return;
        }
        entityManager.createNativeQuery("DELETE FROM email_outbox WHERE email_id IN (SELECT email_id FROM email_outbox "
                        + "WHERE about IN (:about) AND status = :pending FOR UPDATE SKIP LOCKED)")
                .setParameter("about", about)
                .setParameter("pending", EmailStatus.PENDING.name())
                .executeUpdate();
    }

    public void sendDue(Instant now) {
        long started = System.nanoTime();
        boolean sentOne;
        do {
            sentOne = Boolean.TRUE.equals(eachEmail.execute(status -> sendNext(now, now.plusNanos(System.nanoTime() - started))));
        } while (sentOne);
    }

    @Transactional
    public void deleteOld(Instant now) {
        entityManager.createNativeQuery("DELETE FROM email_outbox WHERE (status = :sent AND sent_at <= :cutoff) "
                        + "OR (status = :expired AND send_until <= :cutoff)")
                .setParameter("expired", EmailStatus.EXPIRED.name())
                .setParameter("sent", EmailStatus.SENT.name())
                .setParameter("cutoff", now.minus(KEEP_SENT))
                .executeUpdate();
    }

    private boolean sendNext(Instant now, Instant currentTime) {
        List<?> rows = entityManager.createNativeQuery("SELECT email_id, attempts, recipient, subject, body, send_until "
                        + "FROM email_outbox WHERE status = :pending AND next_attempt_at <= :now "
                        + "ORDER BY next_attempt_at LIMIT 1 FOR UPDATE SKIP LOCKED")
                .setParameter("pending", EmailStatus.PENDING.name())
                .setParameter("now", now)
                .getResultList();
        if (rows.isEmpty()) {
            return false;
        }
        Object[] row = (Object[]) rows.get(0);
        Queued queued = new Queued(((Number) row[0]).longValue(), ((Number) row[1]).intValue(),
                new Email((String) row[2], (String) row[3], (String) row[4]), (Instant) row[5]);
        if (queued.sendUntil() != null && !currentTime.isBefore(queued.sendUntil())) {
            expired(queued);
            return true;
        }
        try {
            sender.send(queued.email());
        } catch (RuntimeException failure) {
            failed(queued, failure, now);
            return true;
        }
        entityManager.createNativeQuery("UPDATE email_outbox SET status = :sent, sent_at = :now, attempts = attempts + 1 "
                        + "WHERE email_id = :id")
                .setParameter("sent", EmailStatus.SENT.name())
                .setParameter("now", now)
                .setParameter("id", queued.id())
                .executeUpdate();
        return true;
    }

    private void freeKeyOfUnsentEmailPastItsLimit(String onceKey, Instant now) {
        entityManager.createNativeQuery("UPDATE email_outbox SET once_key = NULL WHERE once_key = :onceKey "
                        + "AND status IN (:failed, :expired) AND send_until <= :now")
                .setParameter("onceKey", onceKey)
                .setParameter("failed", EmailStatus.FAILED.name())
                .setParameter("expired", EmailStatus.EXPIRED.name())
                .setParameter("now", now)
                .executeUpdate();
    }

    private void expired(Queued queued) {
        entityManager.createNativeQuery("UPDATE email_outbox SET status = :expired WHERE email_id = :id")
                .setParameter("expired", EmailStatus.EXPIRED.name())
                .setParameter("id", queued.id())
                .executeUpdate();
        log.warn("Email {} was not sent in time", queued.id());
    }

    private void failed(Queued queued, RuntimeException failure, Instant now) {
        String error = Objects.toString(failure.getMessage(), failure.getClass().getName());
        if (queued.attempts() < RETRY_WAITS.size()) {
            entityManager.createNativeQuery("UPDATE email_outbox SET next_attempt_at = :retryAt, last_error = :error, "
                            + "attempts = attempts + 1 WHERE email_id = :id")
                    .setParameter("retryAt", now.plus(RETRY_WAITS.get(queued.attempts())))
                    .setParameter("error", error)
                    .setParameter("id", queued.id())
                    .executeUpdate();
            return;
        }
        entityManager.createNativeQuery("UPDATE email_outbox SET status = :failed, last_error = :error, "
                        + "attempts = attempts + 1 WHERE email_id = :id")
                .setParameter("failed", EmailStatus.FAILED.name())
                .setParameter("error", error)
                .setParameter("id", queued.id())
                .executeUpdate();
        log.error("Gave up sending email {} after {} attempts ({}); the error is in email_outbox.last_error",
                queued.id(), queued.attempts() + 1, failure.getClass().getSimpleName());
    }
}
