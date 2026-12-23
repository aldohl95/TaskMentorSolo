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
import java.util.List;
import java.util.Objects;

@Component
public class EmailOutbox {

    private static final Logger log = LoggerFactory.getLogger(EmailOutbox.class);

    private static final Duration KEEP_SENT = Duration.ofDays(30);

    private static final List<Duration> RETRY_WAITS = List.of(Duration.ofMinutes(5), Duration.ofMinutes(30),
            Duration.ofHours(2), Duration.ofHours(6), Duration.ofHours(15));

    private record Queued(long id, int attempts, Email email) {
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
        entityManager.createNativeQuery("INSERT INTO email_outbox (recipient, subject, body, status, next_attempt_at, "
                        + "created_at) VALUES (:to, :subject, :body, :pending, :now, :now)")
                .setParameter("to", email.to())
                .setParameter("subject", email.subject())
                .setParameter("body", email.body())
                .setParameter("pending", EmailStatus.PENDING.name())
                .setParameter("now", now)
                .executeUpdate();
    }

    public void sendDue(Instant now) {
        boolean sentOne;
        do {
            sentOne = Boolean.TRUE.equals(eachEmail.execute(status -> sendNext(now)));
        } while (sentOne);
    }

    @Transactional
    public void deleteOldSent(Instant now) {
        entityManager.createNativeQuery("DELETE FROM email_outbox WHERE status = :sent AND sent_at <= :cutoff")
                .setParameter("sent", EmailStatus.SENT.name())
                .setParameter("cutoff", now.minus(KEEP_SENT))
                .executeUpdate();
    }

    private boolean sendNext(Instant now) {
        List<?> rows = entityManager.createNativeQuery("SELECT email_id, attempts, recipient, subject, body "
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
                new Email((String) row[2], (String) row[3], (String) row[4]));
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
