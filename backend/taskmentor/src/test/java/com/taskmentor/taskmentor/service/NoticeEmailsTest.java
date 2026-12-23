package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.service.NoticeEmails.Cause;
import com.taskmentor.taskmentor.service.NoticeEmails.Notice;
import com.taskmentor.taskmentor.service.NoticeEmails.Session;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoticeEmailsTest {

    private static final NoticeEmails EMAILS = new NoticeEmails("https://taskmentor.example", ZoneId.of("America/Los_Angeles"));

    private static final Session TUESDAY_IN_LIBRARY = new Session(Instant.parse("2027-01-12T23:00:00Z"),
            Instant.parse("2027-01-12T23:30:00Z"), MeetingMode.IN_PERSON, "Library", "204", null, null, ContactDetails.HIDDEN);

    private static final Session THURSDAY_ONLINE = new Session(Instant.parse("2027-01-14T18:00:00Z"),
            Instant.parse("2027-01-14T18:30:00Z"), MeetingMode.ONLINE, null, null, null, null, ContactDetails.HIDDEN);

    private static Notice notice(Cause cause, String reason, boolean canBookAgain, List<Session> sessions) {
        return new Notice(cause, "maya@college.edu", "Maya", "Ana", "Lopez", "Computer Science 101", reason, canBookAgain,
                sessions);
    }

    @Test
    void aMentorCancellingOneSession_givesTheSessionTheReasonAndAWayToBookAgain() {
        Email email = EMAILS.write(notice(Cause.MENTOR_CANCELLED, "I'm sick today", true, List.of(TUESDAY_IN_LIBRARY)));

        assertEquals(new Email("maya@college.edu", "Ana Lopez cancelled your session", """
                Hi Maya,

                Ana Lopez cancelled your session:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204

                Ana's reason: I'm sick today

                You can book another time with Ana in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void aMentorCancellingSeveralSessions_listsEachOneInOneEmail() {
        Email email = EMAILS.write(notice(Cause.MENTOR_CANCELLED, "Office hours are ending early this term", true,
                List.of(TUESDAY_IN_LIBRARY, THURSDAY_ONLINE)));

        assertEquals("Ana Lopez cancelled 2 of your sessions", email.subject());
        assertEquals("""
                Hi Maya,

                Ana Lopez cancelled 2 of your sessions:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204
                  Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online

                Ana's reason: Office hours are ending early this term

                You can book another time with Ana in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void aMove_givesTheOldAndNewTimesAndTheContactDetailsTheBookingAllows() {
        Session online = new Session(Instant.parse("2027-01-14T18:00:00Z"), Instant.parse("2027-01-14T18:30:00Z"),
                MeetingMode.ONLINE, null, null, Instant.parse("2027-01-12T23:00:00Z"), Instant.parse("2027-01-12T23:30:00Z"),
                new ContactDetails("https://meet.example.com/ana", "ana@college.edu", "maya@college.edu"));
        Session inPerson = new Session(Instant.parse("2027-01-21T18:00:00Z"), Instant.parse("2027-01-21T18:30:00Z"),
                MeetingMode.IN_PERSON, "Library", "204", Instant.parse("2027-01-19T23:00:00Z"),
                Instant.parse("2027-01-19T23:30:00Z"), new ContactDetails(null, "ana@college.edu", "maya@college.edu"));

        Email email = EMAILS.write(notice(Cause.MOVED, null, true, List.of(online, inPerson)));

        assertEquals("Ana Lopez moved 2 of your sessions", email.subject());
        assertEquals("""
                Hi Maya,

                Ana Lopez moved 2 of your sessions:

                  Was: Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time)
                  Now: Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online
                  Meeting link: https://meet.example.com/ana
                  Ana's email: ana@college.edu

                  Was: Tuesday, Jan 19, 3:00 PM to 3:30 PM (Pacific Time)
                  Now: Thursday, Jan 21, 10:00 AM to 10:30 AM (Pacific Time), Library 204
                  Ana's email: ana@college.edu

                You can cancel for free any time before a moved session starts: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void aMove_leavesOutContactDetailsTheBookingDoesNotAllow() {
        Session hidden = new Session(Instant.parse("2027-01-14T18:00:00Z"), Instant.parse("2027-01-14T18:30:00Z"),
                MeetingMode.ONLINE, null, null, Instant.parse("2027-01-12T23:00:00Z"), Instant.parse("2027-01-12T23:30:00Z"),
                ContactDetails.HIDDEN);

        String body = EMAILS.write(notice(Cause.MOVED, null, true, List.of(hidden))).body();

        assertFalse(body.contains("Meeting link"), body);
        assertFalse(body.contains("email:"), body);
    }

    @Test
    void anAdminRemovingTheMentor_saysOnlyThatTheyAreNoLongerAvailable_evenIfAReasonIsStored() {
        Email email = EMAILS.write(notice(Cause.MENTOR_REMOVED, "Misconduct report", false,
                List.of(TUESDAY_IN_LIBRARY, THURSDAY_ONLINE)));

        assertEquals("Your 2 sessions with Ana Lopez are cancelled", email.subject());
        assertEquals("""
                Hi Maya,

                Your 2 sessions with Ana Lopez are cancelled:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204
                  Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online

                Ana Lopez is no longer available on TaskMentor.

                You can find another mentor in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void anAdminWithdrawingACourse_namesTheCourseButNeverAReason() {
        Email email = EMAILS.write(notice(Cause.COURSE_WITHDRAWN, "Not part of the pilot", true, List.of(TUESDAY_IN_LIBRARY)));

        assertEquals("Your session with Ana Lopez is cancelled", email.subject());
        assertEquals("""
                Hi Maya,

                Your session with Ana Lopez is cancelled:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204

                Computer Science 101 is no longer offered with Ana Lopez.

                You can book another time with Ana in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void aMentorDroppingACourse_namesTheCourseAndGivesTheirReason() {
        Email email = EMAILS.write(notice(Cause.COURSE_DROPPED, "I'm no longer a TA for it", true,
                List.of(TUESDAY_IN_LIBRARY, THURSDAY_ONLINE)));

        assertEquals("Ana Lopez stopped tutoring Computer Science 101", email.subject());
        assertEquals("""
                Hi Maya,

                Ana Lopez stopped tutoring Computer Science 101, so 2 of your sessions are cancelled:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204
                  Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online

                Ana's reason: I'm no longer a TA for it

                You can book another time with Ana in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void aMentorChangingASessionsCourses_givesTheirReason() {
        Email email = EMAILS.write(notice(Cause.COURSES_CHANGED, "This session is now for Calculus only", true,
                List.of(TUESDAY_IN_LIBRARY)));

        assertEquals("Ana Lopez changed what your session covers", email.subject());
        assertEquals("""
                Hi Maya,

                Ana Lopez changed what your session covers, so your booking is cancelled:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204

                Ana's reason: This session is now for Calculus only

                You can book another time with Ana in TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void aMentorChangingSeveralSessionsCourses_countsTheBookings() {
        String body = EMAILS.write(notice(Cause.COURSES_CHANGED, "Calculus only", true,
                List.of(TUESDAY_IN_LIBRARY, THURSDAY_ONLINE))).body();

        assertTrue(body.contains("Ana Lopez changed what 2 of your sessions cover, so 2 of your bookings are cancelled:"),
                body);
    }

    @Test
    void eachCause_hasItsSubjectForOneSessionAndForSeveral() {
        Map<Cause, List<String>> subjects = new EnumMap<>(Map.of(
                Cause.MENTOR_CANCELLED, List.of("Ana Lopez cancelled your session", "Ana Lopez cancelled 2 of your sessions"),
                Cause.MOVED, List.of("Ana Lopez moved your session", "Ana Lopez moved 2 of your sessions"),
                Cause.MENTOR_REMOVED, List.of("Your session with Ana Lopez is cancelled",
                        "Your 2 sessions with Ana Lopez are cancelled"),
                Cause.COURSE_WITHDRAWN, List.of("Your session with Ana Lopez is cancelled",
                        "Your 2 sessions with Ana Lopez are cancelled"),
                Cause.COURSE_DROPPED, List.of("Ana Lopez stopped tutoring Computer Science 101",
                        "Ana Lopez stopped tutoring Computer Science 101"),
                Cause.COURSES_CHANGED, List.of("Ana Lopez changed what your session covers",
                        "Ana Lopez changed what 2 of your sessions cover")));
        Session moved = new Session(TUESDAY_IN_LIBRARY.startsAt(), TUESDAY_IN_LIBRARY.endsAt(), MeetingMode.IN_PERSON,
                "Library", "204", THURSDAY_ONLINE.startsAt(), THURSDAY_ONLINE.endsAt(), ContactDetails.HIDDEN);

        assertEquals(EnumSet.allOf(Cause.class), subjects.keySet());
        subjects.forEach((cause, expected) -> {
            Session session = cause == Cause.MOVED ? moved : TUESDAY_IN_LIBRARY;
            assertEquals(expected.get(0), EMAILS.write(notice(cause, "Reason", true, List.of(session))).subject());
            assertEquals(expected.get(1), EMAILS.write(notice(cause, "Reason", true, List.of(session, session))).subject());
        });
    }

    @Test
    void aMentorDroppingACourseWithOneBooking_saysThatSessionIsCancelled() {
        String body = EMAILS.write(notice(Cause.COURSE_DROPPED, "No longer a TA", true, List.of(TUESDAY_IN_LIBRARY))).body();

        assertTrue(body.contains("Ana Lopez stopped tutoring Computer Science 101, so your session is cancelled:"), body);
    }

    @Test
    void timesAreCampusClockTimes_onBothSidesOfAClockChange() {
        Session acrossTheChange = new Session(Instant.parse("2027-03-15T22:00:00Z"), Instant.parse("2027-03-15T22:30:00Z"),
                MeetingMode.ONLINE, null, null, Instant.parse("2027-03-13T23:00:00Z"), Instant.parse("2027-03-13T23:30:00Z"),
                ContactDetails.HIDDEN);

        String body = EMAILS.write(notice(Cause.MOVED, null, true, List.of(acrossTheChange))).body();

        assertTrue(body.contains("Was: Saturday, Mar 13, 3:00 PM to 3:30 PM (Pacific Time)"), body);
        assertTrue(body.contains("Now: Monday, Mar 15, 3:00 PM to 3:30 PM (Pacific Time), online"), body);
    }
}
