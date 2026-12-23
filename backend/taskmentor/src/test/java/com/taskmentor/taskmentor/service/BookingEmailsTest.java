package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.service.BookingEmails.Attendee;
import com.taskmentor.taskmentor.service.BookingEmails.DaySession;
import com.taskmentor.taskmentor.service.BookingEmails.Details;
import com.taskmentor.taskmentor.service.BookingEmails.Person;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingEmailsTest {

    private static final BookingEmails EMAILS = new BookingEmails("https://taskmentor.example", ZoneId.of("America/Los_Angeles"));

    private static final Person MAYA = new Person("maya@college.edu", "Maya", "Student");
    private static final Person MIA = new Person("mia@college.edu", "Mia", "Mentor");

    private static final SessionLine TUESDAY_ONLINE = new SessionLine(Instant.parse("2027-01-12T22:00:00Z"),
            Instant.parse("2027-01-12T22:30:00Z"), MeetingMode.ONLINE, null, null);
    private static final SessionLine TUESDAY_IN_LIBRARY = new SessionLine(Instant.parse("2027-01-12T23:00:00Z"),
            Instant.parse("2027-01-13T00:00:00Z"), MeetingMode.IN_PERSON, "Library", "101");

    private static final Instant CANCEL_UNTIL = Instant.parse("2027-01-12T21:00:00Z");
    private static final Instant DAY_BEFORE = Instant.parse("2027-01-11T22:00:00Z");

    private static final Details ONLINE = new Details(MAYA, MIA, TUESDAY_ONLINE, "Resume review", "https://meet.example.com/mia");
    private static final Details IN_LIBRARY = new Details(MAYA, MIA, TUESDAY_IN_LIBRARY, null, null);

    @Test
    void aConfirmation_hasEverythingNeededToTurnUpOrCancel() {
        assertEquals(new Email("maya@college.edu", "You booked a session with Mia Mentor", """
                Hi Maya,

                You booked a session with Mia Mentor:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online
                  Topic: Resume review
                  Meeting link: https://meet.example.com/mia
                  Mia's email: mia@college.edu

                You can cancel until Tuesday, Jan 12, 1:00 PM (Pacific Time): https://taskmentor.example/bookings

                TaskMentor
                """), EMAILS.confirmation(ONLINE, CANCEL_UNTIL, DAY_BEFORE));
    }

    @Test
    void aConfirmationTooLateToCancel_saysToEmailTheMentor_andLeavesOutLinesWithNothingToSay() {
        assertEquals("""
                Hi Maya,

                You booked a session with Mia Mentor:

                  Tuesday, Jan 12, 3:00 PM to 4:00 PM (Pacific Time), Library 101
                  Mia's email: mia@college.edu

                It's too late to cancel in TaskMentor. If you can't come, email Mia.

                TaskMentor
                """, EMAILS.confirmation(IN_LIBRARY, CANCEL_UNTIL, CANCEL_UNTIL).body());
    }

    @Test
    void theDayBefore_theReminderNamesTheTimeAndTheLastMomentToCancel() {
        assertEquals(new Email("maya@college.edu",
                "Reminder: your session with Mia Mentor, Tuesday, Jan 12, 2:00 PM (Pacific Time)", """
                Hi Maya,

                Your session with Mia Mentor is coming up:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online
                  Topic: Resume review
                  Meeting link: https://meet.example.com/mia
                  Mia's email: mia@college.edu

                You can cancel until Tuesday, Jan 12, 1:00 PM (Pacific Time): https://taskmentor.example/bookings

                TaskMentor
                """), EMAILS.dayBefore(ONLINE, CANCEL_UNTIL, DAY_BEFORE));
    }

    @Test
    void anHourBefore_theReminderSaysNothingAboutCancelling() {
        assertEquals(new Email("maya@college.edu",
                "Reminder: your session with Mia Mentor, Tuesday, Jan 12, 3:00 PM (Pacific Time)", """
                Hi Maya,

                Your session with Mia Mentor is coming up:

                  Tuesday, Jan 12, 3:00 PM to 4:00 PM (Pacific Time), Library 101
                  Mia's email: mia@college.edu

                TaskMentor
                """), EMAILS.hourBefore(IN_LIBRARY));
    }

    @Test
    void aMentorIsToldWhoBookedAndWhatTheyWant() {
        assertEquals(new Email("mia@college.edu", "Maya Student booked a session with you", """
                Hi Mia,

                Maya Student booked a session with you:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online
                  Topic: Resume review
                  Maya's email: maya@college.edu
                  Maya's message: It's two pages.
                    Is that too long?

                Open TaskMentor: https://taskmentor.example/mentor/schedule

                TaskMentor
                """), EMAILS.booked(ONLINE, "It's two pages.\nIs that too long?\n"));
    }

    @Test
    void aBookingWithNoTopicOrMessage_leavesThoseLinesOut() {
        String body = """
                Hi Mia,

                Maya Student booked a session with you:

                  Tuesday, Jan 12, 3:00 PM to 4:00 PM (Pacific Time), Library 101
                  Maya's email: maya@college.edu

                Open TaskMentor: https://taskmentor.example/mentor/schedule

                TaskMentor
                """;

        assertEquals(body, EMAILS.booked(IN_LIBRARY, null).body());
        assertEquals(body, EMAILS.booked(IN_LIBRARY, "  ").body());
    }

    @Test
    void aStudentCancelling_givesTheMentorTheReasonButNoAddress() {
        assertEquals(new Email("mia@college.edu", "Maya Student cancelled their session with you", """
                Hi Mia,

                Maya Student cancelled their session with you:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online
                  Reason: I have an exam

                Open TaskMentor: https://taskmentor.example/mentor/schedule

                TaskMentor
                """), EMAILS.studentCancelled(ONLINE, "I have an exam"));
        assertEquals("""
                Hi Mia,

                Maya Student cancelled their session with you:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online

                Open TaskMentor: https://taskmentor.example/mentor/schedule

                TaskMentor
                """, EMAILS.studentCancelled(ONLINE, null).body());
    }

    @Test
    void aNameOrTopicWithLineBreaks_staysOnOneLine_soItCannotFakeAnotherLine() {
        Person broken = new Person("maya@college.edu", "Maya\nBcc", "Student\r\n  Tuesday, 5:00 PM");
        Details booking = new Details(broken, new Person("mia@college.edu", "Mia", "Mentor\n\nHi"), TUESDAY_ONLINE, "Resume\nreview", null);

        List<Email> emails = List.of(EMAILS.confirmation(booking, CANCEL_UNTIL, DAY_BEFORE),
                EMAILS.hourBefore(booking), EMAILS.booked(booking, null), EMAILS.studentCancelled(booking, null));
        assertEquals("You booked a session with Mia Mentor Hi", emails.get(0).subject());
        assertEquals("Maya Bcc Student Tuesday, 5:00 PM booked a session with you", emails.get(2).subject());
        assertTrue(emails.get(0).body().contains("\n  Topic: Resume review\n"), emails.get(0).body());
        emails.forEach(email -> assertFalse((email.subject() + email.body()).contains("\nBcc")
                || email.body().contains("\nreview") || email.body().contains("\n  Tuesday, 5:00 PM"), email.body()));
        assertTrue(EMAILS.mentorDay(MIA, List.of(new DaySession(TUESDAY_ONLINE, false,
                List.of(new Attendee("Maya\n  Tuesday, 5:00 PM", "Resume\nreview"))))).body()
                .contains("online\n    Maya Tuesday, 5:00 PM: Resume review\n\n"));
    }

    @Test
    void aMentorsDay_listsEachSessionWithItsStudentsOrThatItIsADropIn() {
        assertEquals(new Email("mia@college.edu", "Your sessions on Tuesday, Jan 12", """
                Hi Mia,

                Your sessions on Tuesday, Jan 12:

                  Tuesday, Jan 12, 2:00 PM to 2:30 PM (Pacific Time), online
                    Maya Student: Resume review
                    Leo Student
                  Tuesday, Jan 12, 3:00 PM to 4:00 PM (Pacific Time), Library 101
                    Drop-in

                Open TaskMentor: https://taskmentor.example/mentor/schedule

                TaskMentor
                """), EMAILS.mentorDay(MIA, List.of(
                new DaySession(TUESDAY_ONLINE, false, List.of(new Attendee("Maya Student", "Resume review"),
                        new Attendee("Leo Student", null))),
                new DaySession(TUESDAY_IN_LIBRARY, true, List.of()))));
    }
}
