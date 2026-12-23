package com.taskmentor.taskmentor.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.util.CampusTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MentorRemindersTest extends IntegrationTest {

    private static final Duration DAY = Duration.ofHours(24);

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
    private LocalDate day;
    private Mentor mia;
    private Session maya;

    @BeforeEach
    void aMentorAndAStudent() throws Exception {
        today = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        day = LocalDate.now(CAMPUS).plusWeeks(1);
        mia = mentorWithProfile();
        maya = studentWithProfile();
    }

    private Instant at(int hour, int minute) {
        return day.atTime(LocalTime.of(hour, minute)).atZone(CAMPUS).toInstant();
    }

    private long session(int hour, int minute) {
        return createSlot(mia, at(hour, minute), "ONLINE", 3);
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

    private List<Email> remindersToMia() {
        return sender.sentTo(mia.session().email()).stream().filter(email -> email.subject().startsWith("Your sessions on ")).toList();
    }

    private String line(int hour, int minute) {
        Instant startsAt = at(hour, minute);
        return "  " + CampusTime.describe(startsAt, startsAt.plus(Duration.ofMinutes(30)), CAMPUS) + " (Pacific Time), online\n";
    }

    private void assertOnlyReminderLists(String sessions) {
        assertEquals(1, remindersToMia().size());
        String body = remindersToMia().get(0).body();
        assertTrue(body.contains(":\n\n" + sessions + "\nOpen TaskMentor"), body);
    }

    @Test
    void aMentorGetsOneListOfTheDaysBookedSessions_24HoursBeforeTheFirst() throws Exception {
        long task = createTask(mia.session());
        long evening = session(17, 0);
        long morning = session(10, 0);
        session(12, 0);
        book(maya, evening, today);
        slotBookings.book(maya.userId(), new BookingRequest(morning, task, null), today);
        book(studentWithProfile(), morning, today);

        remindAt(at(10, 0).minus(DAY).minusMillis(1));
        assertEquals(List.of(), remindersToMia());

        remindAt(at(10, 0).minus(DAY));
        remindAt(at(10, 0).minus(DAY).plusSeconds(30));
        remindAt(at(17, 0).minus(DAY));
        assertOnlyReminderLists(line(10, 0) + "    Sam Student: Resume Review\n    Sam Student\n" + line(17, 0) + "    Sam Student\n");
        assertEquals("Your sessions on " + CampusTime.describeDay(at(10, 0), CAMPUS), remindersToMia().get(0).subject());
    }

    @Test
    void aDropIn_isListedAndCanBeTheDaysFirstSession() throws Exception {
        Session admin = admin();
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        publishDropIns(mia, course, day, "09:00", "09:30");
        book(maya, session(11, 0), today);

        remindAt(at(9, 0).minus(DAY).minusMillis(1));
        assertEquals(List.of(), remindersToMia());

        remindAt(at(9, 0).minus(DAY));
        assertOnlyReminderLists(line(9, 0) + "    Drop-in\n" + line(11, 0) + "    Sam Student\n");
    }

    @Test
    void aDropInPublishedAtTheLastMinute_doesNotSetTheTime() throws Exception {
        Session admin = admin();
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        publishDropIns(mia, course, day, "09:00", "09:30");
        Instant late = at(9, 0).minus(DAY).plusSeconds(1);
        jdbc.update("UPDATE availability_rules SET created_at = ? WHERE mentor_id = ?", Timestamp.from(late), mia.mentorId());

        remindAt(late.plusSeconds(30));

        assertEquals(List.of(), remindersToMia());
    }

    @Test
    void aDayNobodyBooked_sendsNothing() {
        session(10, 0);

        remindAt(at(10, 0).minus(DAY));

        assertEquals(List.of(), remindersToMia());
    }

    @Test
    void aSessionBookedLate_isListed_butDoesNotChangeWhenTheReminderGoes() {
        long nine = session(9, 0);
        book(maya, session(16, 0), today);
        Instant thatAfternoon = at(13, 0).minus(DAY);

        book(maya, nine, thatAfternoon);
        remindAt(thatAfternoon.plusSeconds(30));
        assertEquals(List.of(), remindersToMia());

        remindAt(at(16, 0).minus(DAY));
        assertOnlyReminderLists(line(9, 0) + "    Sam Student\n" + line(16, 0) + "    Sam Student\n");
    }

    @Test
    void aDayBookedOnlyAtTheLastMinute_sendsNothing() {
        long slotId = session(10, 0);
        Instant late = at(10, 0).minus(DAY).plusSeconds(1);
        book(maya, slotId, late);

        remindAt(late.plusSeconds(30));
        remindAt(at(10, 0).minusSeconds(1));

        assertEquals(List.of(), remindersToMia());
    }

    @Test
    void aSessionMovedIntoTheDayAtTheLastMinute_sendsNothing() {
        Instant original = at(10, 0).plus(Duration.ofDays(5));
        long slotId = createSlot(mia, original, "ONLINE", 3);
        long booking = book(maya, slotId, today);
        Instant late = at(10, 0).minus(DAY).plusSeconds(1);

        slotBookings.moveSessionsOutsideNotice(List.of(new SessionMove(slotId, original, at(10, 0), at(10, 30))),
                Set.of(booking), late);
        remindAt(late.plusSeconds(30));

        assertEquals(List.of(), remindersToMia());
    }

    @Test
    void withSeveralBookingsInASession_theFirstOneStillBookedDecides() throws Exception {
        Session leo = studentWithProfile();
        long slotId = session(10, 0);
        book(maya, slotId, today);
        Instant late = at(10, 0).minus(DAY).plus(Duration.ofHours(4));
        book(leo, slotId, late);
        Mentor other = mentorWithProfile();
        long othersSlot = createSlot(other, at(10, 0).plus(Duration.ofMinutes(30)), "ONLINE", 3);
        long mayasOther = book(maya, othersSlot, today);
        book(leo, othersSlot, late);
        slotBookings.cancel(mayasOther, maya.userId(), null, late.plusSeconds(1));

        remindAt(late.plusSeconds(30));

        assertOnlyReminderLists(line(10, 0) + "    Sam Student\n    Sam Student\n");
        assertTrue(sender.sentTo(other.session().email()).stream().noneMatch(email -> email.subject().startsWith("Your sessions")));
    }

    @Test
    void afterAnOutage_sessionsThatHaveStartedAreLeftOut() {
        book(maya, session(9, 0), today);
        book(maya, session(11, 0), today);

        remindAt(at(9, 0));
        assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
    }

    @Test
    void onceTheLastSessionHasStarted_nothingIsSent() {
        book(maya, session(9, 0), today);

        remindAt(at(9, 0));

        assertEquals(List.of(), remindersToMia());
    }

    @Test
    void aReminderThatKeepsFailingUntilItsFirstSessionStarts_isWrittenAgainForTheRestOfTheDay() {
        book(maya, session(9, 0), today);
        book(maya, session(11, 0), today);
        sender.failFor(mia.session().email(), 1);
        remindAt(at(8, 58));

        remindAt(at(9, 3));
        assertEquals(List.of(), remindersToMia());

        remindAt(at(9, 4));
        assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
    }

    @Test
    void afterADayLongEmailOutage_theRestOfTheDayIsStillListed() {
        book(maya, session(9, 0), today);
        book(maya, session(11, 0), today);
        Instant moment = at(9, 0).minus(DAY);
        sender.failFor(mia.session().email(), 6);
        for (int minutes : new int[]{0, 5, 35, 155, 515, 1415, 1430}) {
            remindAt(moment.plus(Duration.ofMinutes(minutes)));
        }
        assertEquals(List.of(), remindersToMia());

        remindAt(at(9, 1));
        remindAt(at(9, 2));

        assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
    }

    @Test
    void ifASessionIsCancelledBeforeTheReminderIsSent_itIsWrittenAgainWithoutIt() throws Exception {
        long nine = session(9, 0);
        long mayas = book(maya, nine, today);
        book(maya, session(11, 0), today);
        sender.failFor(mia.session().email(), 1);
        Instant moment = at(9, 0).minus(DAY);
        remindAt(moment);

        slotBookings.cancel(mayas, maya.userId(), null, moment.plusSeconds(10));
        remindAt(at(11, 0).minus(DAY));

        assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
    }

    @Test
    void ifADropInIsCancelledBeforeTheReminderIsSent_itIsWrittenAgainWithoutIt() throws Exception {
        Session admin = admin();
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        JsonNode dropIn = publishDropIns(mia, course, day, "09:00", "09:30").get(0);
        book(maya, session(9, 30), today);
        outbox.sendDue(Instant.now());
        sender.failFor(mia.session().email(), 1);
        Instant moment = at(9, 30).minus(DAY);
        remindAt(moment);

        slotBookings.cancelSessions(mia.session().userId(), List.of(dropIn.get("slotId").asLong()), "Ill", moment.plusSeconds(10));
        remindAt(moment.plusSeconds(30));

        assertOnlyReminderLists(line(9, 30) + "    Sam Student\n");
    }

    private enum Change { SHORTENED, MOVED, COURSE_DROPPED, TOPICS_CHANGED, MENTOR_REMOVED }

    @ParameterizedTest
    @EnumSource(Change.class)
    void howeverASessionGoesAway_anUnsentReminderIsWrittenAgainWithoutIt(Change change) throws Exception {
        Session admin = admin();
        long nine = session(9, 0);
        long task = createTask(mia.session());
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        long booking = slotBookings.book(maya.userId(), new BookingRequest(nine, task, null), today).getBookingId();
        book(maya, session(11, 0), today);
        outbox.sendDue(Instant.now());
        sender.failFor(mia.session().email(), 1);
        Instant moment = at(9, 0).minus(DAY);
        remindAt(moment);

        switch (change) {
            case SHORTENED -> slotBookings.cancelSessionsOutsideNotice(List.of(nine), Set.of(booking), "Ill", moment);
            case MOVED -> slotBookings.moveSessionsOutsideNotice(List.of(new SessionMove(nine, at(9, 0),
                    at(9, 0).plus(Duration.ofDays(5)), at(9, 30).plus(Duration.ofDays(5)))), Set.of(booking), moment);
            case COURSE_DROPPED -> slotBookings.cancelForTask(task, CancelledBy.MENTOR, "No longer offered", moment);
            case TOPICS_CHANGED -> doPut("/api/availability/slots/" + nine + "/topics", mia.session(), Map.of("scope", "SESSION",
                    "courseIds", List.of(course), "seenBookingIds", List.of(booking), "cancelReason", "One course only"))
                    .andExpect(status().isOk());
            case MENTOR_REMOVED -> slotBookings.cancelAllNotStarted(mia.mentorId(), moment);
        }
        remindAt(at(11, 0).minus(DAY));

        if (change == Change.MENTOR_REMOVED) {
            assertEquals(List.of(), remindersToMia());
        } else {
            assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
        }
    }

    @Test
    void aBookingAfterTheReminderWasSent_doesNotSendAnother() {
        long eleven = session(11, 0);
        book(maya, session(9, 0), today);
        Instant moment = at(9, 0).minus(DAY);
        remindAt(moment);

        long late = book(maya, eleven, moment.plusSeconds(60));
        remindAt(moment.plusSeconds(90));
        slotBookings.cancel(late, maya.userId(), null, moment.plusSeconds(120));
        remindAt(moment.plusSeconds(150));

        assertEquals(1, remindersToMia().size());
    }

    @Test
    void twoJobsAtTheSameMoment_remindOnce() throws Exception {
        book(maya, session(10, 0), today);
        Instant moment = at(10, 0).minus(DAY);

        CompletableFuture<Void> one = CompletableFuture.runAsync(() -> remindAt(moment));
        CompletableFuture<Void> two = CompletableFuture.runAsync(() -> remindAt(moment));
        CompletableFuture.allOf(one, two).get(60, TimeUnit.SECONDS);

        assertEquals(1, remindersToMia().size());
    }

    private void remindWhileCancelling(long booking, Session student, Instant moment) throws Exception {
        CompletableFuture<Void> job = transaction.execute(cancelling -> {
            slotBookings.cancel(booking, student.userId(), null, moment);
            CompletableFuture<Void> running = CompletableFuture.runAsync(() -> reminders.queueDue(moment));
            waitUntilSomeoneIsBlocked();
            return running;
        });
        job.get(60, TimeUnit.SECONDS);
    }

    @Test
    void aCancellationStillBeingSaved_isWaitedFor_andLeftOutOfTheList() throws Exception {
        Session leo = studentWithProfile();
        long nine = session(9, 0);
        book(maya, session(11, 0), today);
        Instant moment = at(11, 0).minus(DAY);
        long late = book(leo, nine, moment.minusSeconds(60));

        remindWhileCancelling(late, leo, moment);
        remindAt(moment);

        assertOnlyReminderLists(line(11, 0) + "    Sam Student\n");
    }

    @Test
    void ifTheSessionThatSetTheTimeIsBeingCancelled_noReminderIsWritten() throws Exception {
        Session leo = studentWithProfile();
        long nine = session(9, 0);
        long ten = session(10, 0);
        long known = book(maya, session(11, 0), today);
        Instant moment = at(11, 0).minus(DAY);
        book(leo, nine, moment.minusSeconds(60));
        long alsoLate = book(leo, ten, moment.minusSeconds(60));
        sender.failFor(mia.session().email(), 1);
        remindAt(moment);
        slotBookings.cancel(alsoLate, leo.userId(), null, moment.plusSeconds(5));

        remindWhileCancelling(known, maya, moment.plusSeconds(30));
        remindAt(moment.plusSeconds(60));

        assertEquals(List.of(), remindersToMia());
    }
}
