package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.util.CampusTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class RemindersTest extends IntegrationTest {

    private static final Duration DAY = Duration.ofHours(24);
    private static final Duration HOUR = Duration.ofHours(1);

    @Autowired
    private Reminders reminders;

    @Autowired
    private SlotBookings slotBookings;

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private JdbcTemplate jdbc;

    private Instant today;
    private Instant nextWeek;
    private Mentor mia;
    private Session maya;

    @BeforeEach
    void aMentorAndAStudent() throws Exception {
        today = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        nextWeek = today.plus(Duration.ofDays(7));
        mia = mentorWithProfile();
        maya = studentWithProfile();
    }

    private long book(Session student, long slotId, Instant now) {
        long bookingId = slotBookings.book(student.userId(), new BookingRequest(slotId, null, null), now).getBookingId();
        outbox.sendDue(now);
        return bookingId;
    }

    private void remindAt(Instant now) {
        reminders.queueDue(now);
        outbox.sendDue(now);
    }

    private List<Email> remindersTo(Session person) {
        return sender.sentTo(person.email()).stream().filter(email -> email.subject().startsWith("Reminder: ")).toList();
    }

    private static String subjectFor(Instant startsAt) {
        return "Reminder: your session with Mia Mentor, " + CampusTime.describe(startsAt, CAMPUS) + " (Pacific Time)";
    }

    private static List<String> subjects(List<Email> emails) {
        return emails.stream().map(Email::subject).toList();
    }

    private void move(long slotId, long bookingId, Instant from, Instant to, Instant now) {
        slotBookings.moveSessionsOutsideNotice(List.of(new SessionMove(slotId, from, to,
                to.plus(Duration.ofMinutes(30)))), Set.of(bookingId), now);
        outbox.sendDue(now);
    }

    @Test
    void aStudentIsReminded24HoursAndAgain1HourBefore_onceEach_andNotSooner() {
        book(maya, createSlot(mia, nextWeek, "ONLINE", 1), today);

        remindAt(nextWeek.minus(DAY).minusMillis(1));
        assertEquals(List.of(), remindersTo(maya));

        remindAt(nextWeek.minus(DAY));
        remindAt(nextWeek.minus(DAY).plusSeconds(30));
        assertEquals(List.of(subjectFor(nextWeek)), subjects(remindersTo(maya)));
        String dayBefore = remindersTo(maya).get(0).body();
        assertTrue(dayBefore.contains("You can cancel until "), dayBefore);
        assertTrue(dayBefore.contains("Meeting link: https://meet.example.com/abc"), dayBefore);

        remindAt(nextWeek.minus(HOUR).minusMillis(1));
        assertEquals(1, remindersTo(maya).size());

        remindAt(nextWeek.minus(HOUR));
        remindAt(nextWeek.minus(HOUR).plusSeconds(30));
        assertEquals(2, remindersTo(maya).size());
        String hourBefore = remindersTo(maya).get(1).body();
        assertFalse(hourBefore.contains("cancel"), hourBefore);
    }

    @Test
    void aReminderWhoseMomentHadPassedWhenTheyBooked_isSkipped() throws Exception {
        Session leo = studentWithProfile();
        Instant inFiveHours = today.plus(Duration.ofHours(5));
        Instant inHalfAnHour = today.plus(Duration.ofMinutes(30));
        book(maya, createSlot(mia, inFiveHours, "ONLINE", 1), today);
        book(leo, createSlot(mia, inHalfAnHour, "ONLINE", 1), today);

        remindAt(today.plusSeconds(30));
        assertEquals(List.of(), remindersTo(maya));

        remindAt(inHalfAnHour.minusSeconds(1));
        assertEquals(List.of(), remindersTo(leo));

        remindAt(inFiveHours.minus(HOUR));
        assertEquals(1, remindersTo(maya).size());
    }

    @Test
    void aReminderBookedExactlyAtItsMoment_stillGoesOut() {
        book(maya, createSlot(mia, nextWeek, "ONLINE", 1), nextWeek.minus(DAY));

        remindAt(nextWeek.minus(DAY));

        assertEquals(1, remindersTo(maya).size());
    }

    @Test
    void afterAnOutage_aLateReminderGoesOutOnlyWhileItIsUseful() {
        Instant[] starts = {nextWeek, nextWeek.plus(Duration.ofDays(1)), nextWeek.plus(Duration.ofDays(2)),
                nextWeek.plus(Duration.ofDays(3))};
        for (Instant start : starts) {
            book(maya, createSlot(mia, start, "ONLINE", 1), today);
        }

        remindAt(starts[0].minus(HOUR).minusSeconds(60));
        assertEquals(List.of(subjectFor(starts[0])), subjects(remindersTo(maya)));
        assertTrue(remindersTo(maya).get(0).body().contains("cancel"));

        remindAt(starts[1].minus(HOUR));
        assertEquals(List.of(subjectFor(starts[0]), subjectFor(starts[1])), subjects(remindersTo(maya)));
        assertFalse(remindersTo(maya).get(1).body().contains("cancel"));

        remindAt(starts[2].minusSeconds(60));
        assertEquals(3, remindersTo(maya).size());

        remindAt(starts[3]);
        assertEquals(3, remindersTo(maya).size());
    }

    @Test
    void aReminderThatFailsToSend_isNotRetriedOnceItIsTooLate() throws Exception {
        Session leo = studentWithProfile();
        long slotId = createSlot(mia, nextWeek, "ONLINE", 2);
        book(maya, slotId, today);
        sender.failFor(maya.email(), 1);
        remindAt(nextWeek.minus(HOUR).minusSeconds(60));

        remindAt(nextWeek.minus(HOUR).plus(Duration.ofMinutes(10)));

        assertEquals(1, remindersTo(maya).size());
        assertFalse(remindersTo(maya).get(0).body().contains("cancel"));

        book(leo, slotId, today);
        sender.failFor(leo.email(), 1);
        remindAt(nextWeek.minusSeconds(60));
        remindAt(nextWeek.plus(Duration.ofMinutes(10)));
        assertEquals(List.of(), remindersTo(leo));
    }

    @Test
    void afterAMove_remindersFollowTheNewTime() {
        long slotId = createSlot(mia, nextWeek, "ONLINE", 1);
        long booking = book(maya, slotId, today);
        remindAt(nextWeek.minus(DAY));
        Instant later = nextWeek.plus(Duration.ofDays(3));

        move(slotId, booking, nextWeek, later, nextWeek.minus(DAY).plusSeconds(60));
        remindAt(nextWeek.minus(HOUR));
        assertEquals(List.of(subjectFor(nextWeek)), subjects(remindersTo(maya)));

        remindAt(later.minus(DAY));
        remindAt(later.minus(HOUR));
        assertEquals(List.of(subjectFor(nextWeek), subjectFor(later), subjectFor(later)), subjects(remindersTo(maya)));
    }

    @Test
    void aSessionMovedToLessThan24HoursAway_skipsThe24HourReminder() {
        long slotId = createSlot(mia, nextWeek, "ONLINE", 1);
        long booking = book(maya, slotId, today);
        Instant movedAt = today.plus(Duration.ofDays(3));
        Instant soon = movedAt.plus(Duration.ofHours(6));

        move(slotId, booking, nextWeek, soon, movedAt);
        remindAt(movedAt.plusSeconds(30));
        assertEquals(List.of(), remindersTo(maya));

        remindAt(soon.minus(HOUR));
        assertEquals(1, remindersTo(maya).size());
    }

    @Test
    void aCancelledBooking_getsNoReminder_evenOneAlreadyWaitingToBeSentAgain(CapturedOutput output) throws Exception {
        Session leo = studentWithProfile();
        long slotId = createSlot(mia, nextWeek, "ONLINE", 2);
        long mayas = book(maya, slotId, today);
        long leos = book(leo, slotId, today);
        slotBookings.cancel(mayas, maya.userId(), null, today.plusSeconds(60));
        sender.failFor(leo.email(), 1);

        remindAt(nextWeek.minus(DAY));
        slotBookings.cancel(leos, leo.userId(), null, nextWeek.minus(DAY).plusSeconds(60));
        remindAt(nextWeek.minus(DAY).plus(Duration.ofMinutes(10)));

        assertEquals(List.of(), remindersTo(maya));
        assertEquals(List.of(), remindersTo(leo));
        assertFalse(output.getOut().contains("A reminder could not be written"), "a cancelled booking was still picked up");
    }

    @Test
    void twoSessionsOnOneDay_giveSeparateReminders() {
        Instant second = nextWeek.plus(Duration.ofMinutes(30));
        book(maya, createSlot(mia, nextWeek, "ONLINE", 1), today);
        book(maya, createSlot(mia, second, "ONLINE", 1), today);

        remindAt(second.minus(DAY));

        assertEquals(Set.of(subjectFor(nextWeek), subjectFor(second)), Set.copyOf(subjects(remindersTo(maya))));
    }

    @Test
    void whenTheClocksChange_24HoursIsStill24Hours() {
        Instant clocksChange = CAMPUS.getRules().nextTransition(nextWeek).getInstant();
        Instant start = clocksChange.plus(Duration.ofHours(12));
        book(maya, createSlot(mia, start, "ONLINE", 1), today);

        remindAt(start.minus(DAY).minusMillis(1));
        assertEquals(List.of(), remindersTo(maya));

        remindAt(start.minus(DAY));
        assertEquals(1, remindersTo(maya).size());
    }

    @Test
    void twoJobsAtTheSameMoment_remindOnce() throws Exception {
        book(maya, createSlot(mia, nextWeek, "ONLINE", 1), today);
        Instant moment = nextWeek.minus(DAY);

        CompletableFuture<Void> one = CompletableFuture.runAsync(() -> remindAt(moment));
        CompletableFuture<Void> two = CompletableFuture.runAsync(() -> remindAt(moment));
        CompletableFuture.allOf(one, two).get(60, TimeUnit.SECONDS);

        assertEquals(1, remindersTo(maya).size());
    }

    @Test
    void aCancellationStillBeingSaved_isWaitedFor_andLeavesNoReminder() throws Exception {
        long booking = book(maya, createSlot(mia, nextWeek, "ONLINE", 1), today);
        Instant moment = nextWeek.minus(DAY);
        remindAt(moment.minusSeconds(1));

        CompletableFuture<Void> job = transaction.execute(cancelling -> {
            slotBookings.cancel(booking, maya.userId(), null, moment);
            CompletableFuture<Void> running = CompletableFuture.runAsync(() -> remindAt(moment));
            waitUntilSomeoneIsBlocked();
            return running;
        });
        job.get(60, TimeUnit.SECONDS);
        outbox.sendDue(moment);

        assertEquals(List.of(), remindersTo(maya));
    }

    @Test
    void aReminderThatCannotBeWritten_isLoggedWithoutTheAddress_andTheOthersStillGoOut(CapturedOutput output) throws Exception {
        Session leo = studentWithProfile();
        long slotId = createSlot(mia, nextWeek, "ONLINE", 2);
        book(maya, slotId, today);
        book(leo, slotId, today);
        Instant moment = nextWeek.minus(DAY);
        remindAt(moment.minusSeconds(1));

        jdbc.execute("ALTER TABLE email_outbox ADD CONSTRAINT refuse_one_address CHECK (recipient <> '" + maya.email()
                + "') NOT VALID");
        try {
            remindAt(moment);
        } finally {
            jdbc.execute("ALTER TABLE email_outbox DROP CONSTRAINT refuse_one_address");
        }

        assertEquals(1, remindersTo(leo).size());
        assertEquals(List.of(), remindersTo(maya));
        assertTrue(output.getOut().contains("A reminder could not be written"), "nothing was logged");
        assertTrue(output.getOut().contains("refuse_one_address"), "the log does not say which rule refused it");
        assertFalse(output.getOut().contains(maya.email()), "the student's address reached the log");
    }
}
