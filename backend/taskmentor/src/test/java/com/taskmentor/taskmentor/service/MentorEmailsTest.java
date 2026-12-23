package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.service.MentorEmails.Recipient;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MentorEmailsTest {

    private static final MentorEmails EMAILS = new MentorEmails("https://taskmentor.example", ZoneId.of("America/Los_Angeles"));

    private static final Recipient ANA = new Recipient("ana@college.edu", "Ana");

    private static final SessionLine TUESDAY_IN_LIBRARY = new SessionLine(Instant.parse("2027-01-12T23:00:00Z"),
            Instant.parse("2027-01-12T23:30:00Z"), MeetingMode.IN_PERSON, "Library", "204");

    private static final SessionLine THURSDAY_ONLINE = new SessionLine(Instant.parse("2027-01-14T18:00:00Z"),
            Instant.parse("2027-01-14T18:30:00Z"), MeetingMode.ONLINE, null, null);

    @Test
    void approvingAMentor_namesTheCoursesStillWaiting() {
        Email email = EMAILS.approved(ANA, List.of("Computer Science 101", "Mathematics 220"));

        assertEquals(new Email("ana@college.edu", "Your TaskMentor mentor profile is approved", """
                Hi Ana,

                Your TaskMentor mentor profile is approved.

                You can now add sessions.

                Still waiting for review: Computer Science 101, Mathematics 220. You'll get an email for each.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void refusingAMentor_givesTheAdminsExactReasonAndHowToSendAgain() {
        Email email = EMAILS.refused(ANA, "Please add your availability for finals week.\nThanks!");

        assertEquals(new Email("ana@college.edu", "Your TaskMentor mentor profile wasn't approved", """
                Hi Ana,

                Your TaskMentor mentor profile wasn't approved.

                Reason: Please add your availability for finals week.
                Thanks!

                You can change your profile and send it again from My Profile.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void restoringAMentor_saysTheirEarlierSessionsStayCancelled() {
        Email email = EMAILS.restored(ANA);

        assertEquals(new Email("ana@college.edu", "You're a TaskMentor mentor again", """
                Hi Ana,

                You're a TaskMentor mentor again.

                Your earlier sessions stay cancelled. You can add new ones.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void removingAMentor_givesTheReasonAndListsEveryCancelledSession() {
        Email email = EMAILS.removed(ANA, "Missed three sessions in a row",
                List.of(TUESDAY_IN_LIBRARY, THURSDAY_ONLINE), true);

        assertEquals(new Email("ana@college.edu", "You've been removed as a TaskMentor mentor", """
                Hi Ana,

                You've been removed as a TaskMentor mentor.

                Reason: Missed three sessions in a row

                These upcoming sessions were cancelled:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204
                  Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online

                Students who had booked them were told.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void removingAMentorWithNoSessions_leavesOutTheListAndTheStudentsLine() {
        Email email = EMAILS.removed(ANA, "Missed three sessions in a row", List.of(), false);

        assertEquals("""
                Hi Ana,

                You've been removed as a TaskMentor mentor.

                Reason: Missed three sessions in a row

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void removingAMentorWhoseSessionsNobodyBooked_listsThemWithoutTheStudentsLine() {
        Email email = EMAILS.removed(ANA, "Missed three sessions in a row",
                List.of(THURSDAY_ONLINE), false);

        assertTrue(email.body().contains("These upcoming sessions were cancelled:"), email.body());
        assertFalse(email.body().contains("Students"), email.body());
    }

    @Test
    void approvingACourse_saysStudentsCanBookItIncludingInSessionsThatListIt() {
        Email email = EMAILS.courseApproved(ANA, "Computer Science 101");

        assertEquals(new Email("ana@college.edu", "Computer Science 101 is approved", """
                Hi Ana,

                Computer Science 101 is approved.

                Students can now book Computer Science 101, including in any of your sessions that list it.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void refusingACourse_givesTheAdminsExactReasonAndHowToAskAgain() {
        Email email = EMAILS.courseRefused(ANA, "Computer Science 101",
                "We already have three tutors for this course");

        assertEquals(new Email("ana@college.edu", "Computer Science 101 wasn't approved", """
                Hi Ana,

                Computer Science 101 wasn't approved.

                Reason: We already have three tutors for this course

                You can ask again from the Courses tab.

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void withdrawingACourse_givesTheReasonTheCancelledBookingsAndThePausedSessions() {
        Email email = EMAILS.courseWithdrawn(ANA, "Computer Science 101",
                "Students reported missed sessions", List.of(TUESDAY_IN_LIBRARY), List.of(THURSDAY_ONLINE));

        assertEquals(new Email("ana@college.edu", "Approval for Computer Science 101 was taken back", """
                Hi Ana,

                Approval for Computer Science 101 was taken back.

                Reason: Students reported missed sessions

                Bookings for Computer Science 101 were cancelled in these sessions, and the students were told:

                  Tuesday, Jan 12, 3:00 PM to 3:30 PM (Pacific Time), Library 204

                These sessions now list no approved course, so students can't book them. Change their courses or ask for Computer Science 101 again:

                  Thursday, Jan 14, 10:00 AM to 10:30 AM (Pacific Time), online

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """), email);
    }

    @Test
    void withdrawingACourseWithNoBookingsOrPausedSessions_givesOnlyTheReason() {
        Email email = EMAILS.courseWithdrawn(ANA, "Computer Science 101",
                "Students reported missed sessions", List.of(), List.of());

        assertEquals("""
                Hi Ana,

                Approval for Computer Science 101 was taken back.

                Reason: Students reported missed sessions

                Open TaskMentor: https://taskmentor.example/dashboard

                TaskMentor
                """, email.body());
    }

    @Test
    void approvingAMentorWithNoCoursesWaiting_leavesOutTheWaitingLine() {
        Email email = EMAILS.approved(ANA, List.of());

        assertFalse(email.body().contains("Still waiting"), email.body());
    }
}
