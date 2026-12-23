package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.service.EmailOutbox;
import com.taskmentor.taskmentor.service.EmailOutbox.Delivery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class EmailOutboxTest extends IntegrationTest {

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private JdbcTemplate jdbc;

    private static String address() {
        return "maya-" + UUID.randomUUID() + "@college.edu";
    }

    private Email queue(String to, Instant now) {
        Email email = new Email(to, "Ana Lopez cancelled your session", "Hi Maya");
        transaction.executeWithoutResult(status -> outbox.add(email, now));
        return email;
    }

    @Test
    void sendDue_sendsAQueuedEmailOnce() {
        Instant now = Instant.now();
        String maya = address();
        Email email = queue(maya, now);

        outbox.sendDue(now);
        outbox.sendDue(now.plusSeconds(60));

        assertEquals(List.of(email), sender.sentTo(maya));
    }

    @Test
    void add_refusesToRunOutsideTheChangesTransaction() {
        assertThrows(IllegalTransactionStateException.class,
                () -> outbox.add(new Email(address(), "Subject", "Body"), Instant.now()));
    }

    @Test
    void anEmailAddedInAChangeThatRollsBack_isNeverSent() {
        Instant now = Instant.now();
        String maya = address();

        transaction.executeWithoutResult(status -> {
            outbox.add(new Email(maya, "Subject", "Body"), now);
            status.setRollbackOnly();
        });
        outbox.sendDue(now);

        assertEquals(List.of(), sender.sentTo(maya));
    }

    @Test
    void aFailedSend_isTriedAgainAfterFiveMinutesAndNotSooner() {
        Instant now = Instant.now();
        String maya = address();
        Email email = queue(maya, now);
        sender.failFor(maya, 1);

        outbox.sendDue(now);
        outbox.sendDue(now.plus(Duration.ofMinutes(5)).minusSeconds(1));
        assertEquals(List.of(), sender.sentTo(maya));

        outbox.sendDue(now.plus(Duration.ofMinutes(5)));
        assertEquals(List.of(email), sender.sentTo(maya));
    }

    @Test
    void aSendThatKeepsFailing_isGivenUpAfterAboutADay_andTheFailureIsLogged(CapturedOutput output) {
        Instant now = Instant.now();
        String maya = address();
        queue(maya, now);
        sender.failFor(maya, Integer.MAX_VALUE);

        Instant attempt = now;
        for (Duration wait : List.of(Duration.ZERO, Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2),
                Duration.ofHours(6), Duration.ofHours(15))) {
            attempt = attempt.plus(wait);
            outbox.sendDue(attempt);
        }
        assertEquals(6, sender.attemptsTo(maya));
        assertTrue(Duration.between(now, attempt).compareTo(Duration.ofHours(23)) > 0);
        assertTrue(output.getOut().contains("Gave up sending email"), "no error was logged");
        assertFalse(output.getOut().contains(maya), "the recipient's address reached the log");

        outbox.sendDue(attempt.plus(Duration.ofDays(2)));
        assertEquals(6, sender.attemptsTo(maya));
    }

    @Test
    void twoSendsAtOnce_neverSendTheSameEmailTwice_andTheSecondDoesNotWaitForTheFirst() throws Exception {
        Instant now = Instant.now();
        String maya = address();
        Email email = queue(maya, now);
        RecordingEmailSender.Hold hold = sender.holdNextSendTo(maya);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = threads.submit(() -> outbox.sendDue(now));
            assertTrue(hold.awaitHeld(), "the first send never started");

            Future<?> second = threads.submit(() -> outbox.sendDue(now));
            try {
                second.get(5, TimeUnit.SECONDS);
            } finally {
                hold.release();
            }
            first.get(10, TimeUnit.SECONDS);
        } finally {
            threads.shutdownNow();
        }

        assertEquals(List.of(email), sender.sentTo(maya));
    }

    private int rowsTo(String address) {
        return jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE recipient = ?", Integer.class, address);
    }

    @Test
    void sentEmails_areDeletedAfterThirtyDays_butPendingAndFailedOnesStay() {
        Instant sentAt = Instant.now();
        String sent = address();
        String pending = address();
        String failed = address();
        queue(sent, sentAt);
        queue(failed, sentAt);
        sender.failFor(failed, Integer.MAX_VALUE);
        Instant attempt = sentAt;
        for (Duration wait : List.of(Duration.ZERO, Duration.ofMinutes(5), Duration.ofMinutes(30), Duration.ofHours(2),
                Duration.ofHours(6), Duration.ofHours(15))) {
            attempt = attempt.plus(wait);
            outbox.sendDue(attempt);
        }
        queue(pending, sentAt.plus(Duration.ofDays(60)));

        outbox.deleteOld(sentAt.plus(Duration.ofDays(30)).minusSeconds(1));
        assertEquals(1, rowsTo(sent));

        outbox.deleteOld(sentAt.plus(Duration.ofDays(30)));
        assertEquals(0, rowsTo(sent));
        assertEquals(1, rowsTo(pending));
        assertEquals(1, rowsTo(failed));
    }

    private String statusOf(String address) {
        return jdbc.queryForObject("SELECT status FROM email_outbox WHERE recipient = ?", String.class, address);
    }

    private Email queue(String to, Delivery delivery, Instant now) {
        Email email = new Email(to, "Reminder: your session with Ana Lopez", "Hi Maya");
        transaction.executeWithoutResult(status -> outbox.add(email, delivery, now));
        return email;
    }

    private void removeUnsent(String about) {
        transaction.executeWithoutResult(status -> outbox.removeUnsent(List.of(about)));
    }

    private static Delivery until(Instant sendUntil) {
        return new Delivery("booking/" + UUID.randomUUID(), UUID.randomUUID().toString(), sendUntil);
    }

    @Test
    void anEmailWithAKey_isQueuedOnlyOnce_evenAfterItWasSent() {
        Instant now = Instant.now();
        String maya = address();
        Delivery reminder = until(now.plus(Duration.ofHours(1)));
        Email email = queue(maya, reminder, now);

        queue(maya, reminder, now);
        outbox.sendDue(now);
        queue(maya, reminder, now);
        outbox.sendDue(now);

        assertEquals(List.of(email), sender.sentTo(maya));
    }

    @Test
    void anEmailIsSentUntilItsLimit_andNeverAtOrAfterIt() {
        Instant now = Instant.now();
        String inTime = address();
        String tooLate = address();
        Email email = queue(inTime, until(now.plusSeconds(60)), now);
        queue(tooLate, until(now), now);

        outbox.sendDue(now);

        assertEquals(List.of(email), sender.sentTo(inTime));
        assertEquals(0, sender.attemptsTo(tooLate));
        assertEquals("EXPIRED", statusOf(tooLate));
    }

    @Test
    void anEmailThatBecomesTooLateWhileOthersAreSending_isNotSent() throws Exception {
        Instant now = Instant.now();
        String slow = address();
        String maya = address();
        queue(slow, now.minusSeconds(1));
        queue(maya, until(now.plusSeconds(1)), now);
        RecordingEmailSender.Hold hold = sender.holdNextSendTo(slow);
        ExecutorService thread = Executors.newSingleThreadExecutor();
        try {
            Future<?> run = thread.submit(() -> outbox.sendDue(now));
            assertTrue(hold.awaitHeld(), "the slow send never started");
            Thread.sleep(1100);
            hold.release();
            run.get(10, TimeUnit.SECONDS);
        } finally {
            thread.shutdownNow();
        }

        assertEquals(1, sender.sentTo(slow).size());
        assertEquals(0, sender.attemptsTo(maya));
        assertEquals("EXPIRED", statusOf(maya));
    }

    @Test
    void aFailedSend_isNotTriedAgainAfterItsLimit() {
        Instant now = Instant.now();
        String maya = address();
        queue(maya, until(now.plus(Duration.ofMinutes(5))), now);
        sender.failFor(maya, 1);

        outbox.sendDue(now);
        outbox.sendDue(now.plus(Duration.ofMinutes(5)));

        assertEquals(1, sender.attemptsTo(maya));
        assertEquals("EXPIRED", statusOf(maya));
    }

    @Test
    void expiredEmails_areDeletedThirtyDaysAfterTheirLimit() {
        Instant now = Instant.now();
        String maya = address();
        queue(maya, until(now), now);
        outbox.sendDue(now);

        outbox.deleteOld(now.plus(Duration.ofDays(30)).minusSeconds(1));
        assertEquals(1, rowsTo(maya));

        outbox.deleteOld(now.plus(Duration.ofDays(30)));
        assertEquals(0, rowsTo(maya));
    }

    @Test
    void removingUnsentEmails_takesOnlyThoseAboutThatThing_andKeepsSentAndFailedOnes() {
        Instant now = Instant.now();
        String about = "booking/" + UUID.randomUUID();
        String sent = address();
        String failed = address();
        String retrying = address();
        String waiting = address();
        String other = address();
        queue(failed, new Delivery(about, null, null), now.minus(Duration.ofDays(2)));
        jdbc.update("UPDATE email_outbox SET status = 'FAILED' WHERE recipient = ?", failed);
        queue(sent, new Delivery(about, null, null), now);
        queue(retrying, new Delivery(about, null, null), now);
        sender.failFor(retrying, 1);
        outbox.sendDue(now);
        queue(waiting, new Delivery(about, null, null), now);
        queue(other, until(null), now);

        removeUnsent(about);

        assertEquals(List.of(1, 1, 0, 0, 1), List.of(rowsTo(sent), rowsTo(failed), rowsTo(retrying), rowsTo(waiting), rowsTo(other)));
    }

    @Test
    void removingAnEmailThatIsBeingSent_doesNotWaitForIt() throws Exception {
        Instant now = Instant.now();
        String maya = address();
        Delivery delivery = until(null);
        queue(maya, delivery, now);
        RecordingEmailSender.Hold hold = sender.holdNextSendTo(maya);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<?> sending = threads.submit(() -> outbox.sendDue(now));
            assertTrue(hold.awaitHeld(), "the send never started");
            Future<?> removing = threads.submit(() -> removeUnsent(delivery.about()));
            try {
                removing.get(5, TimeUnit.SECONDS);
            } finally {
                hold.release();
            }
            sending.get(10, TimeUnit.SECONDS);
        } finally {
            threads.shutdownNow();
        }

        assertEquals(1, sender.sentTo(maya).size());
    }
}
