package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.service.EmailOutbox;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MentorEmailsApiTest extends IntegrationTest {

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
    }

    private List<Email> emailsTo(Mentor mentor) {
        outbox.sendDue(Instant.now());
        return sender.sentTo(mentor.session().email());
    }

    private String adminUrl(Mentor mentor, String action) {
        return "/api/admin/mentors/" + mentor.mentorId() + "/" + action;
    }

    @Test
    void approvingAMentor_emailsThemNamingOnlyTheCoursesStillWaiting() throws Exception {
        Mentor mia = waitingMentor(PROFESSIONAL);
        String subject = uniqueSubject();
        long subjectId = createSubject(admin, subject);
        askForCourse(mia, subjectId, "101");
        long withdrawnRequest = askForCourse(mia, subjectId, "220");
        doDelete("/api/mentors/courses/" + withdrawnRequest, mia.session()).andExpect(status().is2xxSuccessful());

        doPost(adminUrl(mia, "approve"), admin, Map.of("standing", "PROFESSIONAL")).andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertEquals("Your TaskMentor mentor profile is approved", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Still waiting for review: " + subject + " 101. "), emails.get(0).body());
    }

    @Test
    void refusingAMentor_emailsThemTheAdminsReason() throws Exception {
        Mentor mia = waitingMentor(PROFESSIONAL);

        doPost(adminUrl(mia, "refuse"), admin, Map.of("reason", "Please add your availability for finals week"))
                .andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertEquals("Your TaskMentor mentor profile wasn't approved", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Reason: Please add your availability for finals week\n"),
                emails.get(0).body());
    }

    @Test
    void restoringAMentor_emailsThemThatTheyAreAMentorAgain() throws Exception {
        Mentor mia = mentorWithProfile();
        doPost(adminUrl(mia, "remove"), admin, Map.of("reason", "Missed three sessions")).andExpect(status().isOk());
        int beforeRestore = emailsTo(mia).size();

        doPost(adminUrl(mia, "restore"), admin, Map.of()).andExpect(status().isOk());

        List<Email> all = emailsTo(mia);
        List<Email> emails = all.subList(beforeRestore, all.size());
        assertEquals(1, emails.size());
        assertEquals("You're a TaskMentor mentor again", emails.get(0).subject());
    }

    private static long sessionLines(Email email) {
        return email.body().lines().filter(line -> line.startsWith("  ")).count();
    }

    @Test
    void removingAMentor_emailsThemTheReasonAndEveryCancelledSessionBookedOrNot() throws Exception {
        Mentor mia = mentorWithProfile();
        long booked = createSlot(mia, Duration.ofDays(7), "IN_PERSON", 2);
        createSlot(mia, Duration.ofDays(8), "IN_PERSON", 2);
        createBooking(studentWithProfile(), booked);

        doPost(adminUrl(mia, "remove"), admin, Map.of("reason", "Missed three sessions")).andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        Email email = emails.get(0);
        assertEquals("You've been removed as a TaskMentor mentor", email.subject());
        assertTrue(email.body().contains("Reason: Missed three sessions\n"), email.body());
        assertEquals(2, sessionLines(email), email.body());
        assertTrue(email.body().contains("Students who had booked them were told."), email.body());
    }

    @Test
    void approvingACourse_emailsTheMentor() throws Exception {
        Mentor mia = mentorWithProfile();
        String subject = uniqueSubject();
        long courseId = askForCourse(mia, createSubject(admin, subject), "101");

        doPost("/api/admin/courses/" + courseId + "/approve", admin, Map.of()).andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertEquals(subject + " 101 is approved", emails.get(0).subject());
    }

    @Test
    void refusingACourse_emailsTheMentorTheAdminsReason() throws Exception {
        Mentor mia = mentorWithProfile();
        String subject = uniqueSubject();
        long courseId = askForCourse(mia, createSubject(admin, subject), "101");

        doPost("/api/admin/courses/" + courseId + "/refuse", admin, Map.of("reason", "Enough tutors already"))
                .andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertEquals(subject + " 101 wasn't approved", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Reason: Enough tutors already\n"), emails.get(0).body());
    }

    private long sessionIn(Mentor mentor, Duration untilStart, String room, Long... onlyCourseIds) {
        long slotId = createSlot(mentor, untilStart, "IN_PERSON", 2);
        jdbc.update("UPDATE slots SET room = ?, courses_only = ? WHERE slot_id = ?", room, onlyCourseIds.length > 0,
                slotId);
        for (Long courseId : onlyCourseIds) {
            jdbc.update("INSERT INTO slot_courses (slot_id, course_id) VALUES (?, ?)", slotId, courseId);
        }
        return slotId;
    }

    private void withdraw(long courseId, String reason) throws Exception {
        doPost("/api/admin/courses/" + courseId + "/withdraw", admin, Map.of("reason", reason)).andExpect(status().isOk());
    }

    private static Email last(List<Email> emails) {
        return emails.get(emails.size() - 1);
    }

    @Test
    void withdrawingACourse_listsTheSessionsWithCancelledBookingsAndOnlyTheSessionsItPaused() throws Exception {
        Mentor mia = mentorWithProfile();
        String subject = uniqueSubject();
        long subjectId = createSubject(admin, subject);
        long withdrawn = approvedCourse(admin, mia, subjectId, "101");
        long stillApproved = approvedCourse(admin, mia, subjectId, "102");
        long withdrawnEarlier = approvedCourse(admin, mia, subjectId, "103");
        long booked = sessionIn(mia, Duration.ofDays(7), "anyTopicBooked");
        createBooking(studentWithProfile(), booked, tutoringTask(withdrawn));
        sessionIn(mia, Duration.ofDays(8), "onlyWithdrawn", withdrawn);
        sessionIn(mia, Duration.ofDays(9), "withdrawnAndApproved", withdrawn, stillApproved);
        sessionIn(mia, Duration.ofDays(10), "anyTopic");
        sessionIn(mia, Duration.ofDays(11), "onlyEarlier", withdrawnEarlier);
        sessionIn(mia, Duration.ofMinutes(-10), "alreadyStarted", withdrawn);
        long cancelledSession = sessionIn(mia, Duration.ofDays(12), "cancelled", withdrawn);
        jdbc.update("UPDATE slots SET status = 'CANCELLED' WHERE slot_id = ?", cancelledSession);
        withdraw(withdrawnEarlier, "Not offered this term");
        int before = emailsTo(mia).size();

        withdraw(withdrawn, "Students reported missed sessions");

        List<Email> emails = emailsTo(mia);
        assertEquals(before + 1, emails.size());
        Email email = last(emails);
        assertEquals("Approval for " + subject + " 101 was taken back", email.subject());
        assertTrue(Pattern.compile("""
                Reason: Students reported missed sessions

                Bookings for [^\n]+ were cancelled in these sessions, and the students were told:

                  [^\n]+, Baker Hall anyTopicBooked

                These sessions now list no approved course, so students can't book them\\. [^\n]+:

                  [^\n]+, Baker Hall onlyWithdrawn

                Open TaskMentor""").matcher(email.body()).find(), email.body());
    }

    @Test
    void withdrawingACourseTheMentorAlreadyDropped_listsTheKeptBookingsButNoPausedSessions() throws Exception {
        Mentor mia = mentorWithProfile();
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        long booked = sessionIn(mia, Duration.ofDays(7), "anyTopicBooked");
        createBooking(studentWithProfile(), booked, tutoringTask(course));
        sessionIn(mia, Duration.ofDays(8), "onlyDropped", course);
        doPost("/api/mentors/courses/" + course + "/drop", mia.session(), Map.of("keepBookings", true))
                .andExpect(status().isOk());
        int before = emailsTo(mia).size();

        withdraw(course, "Dropped without notice");

        List<Email> emails = emailsTo(mia);
        assertEquals(before + 1, emails.size());
        String body = last(emails).body();
        assertTrue(body.contains("Baker Hall anyTopicBooked"), body);
        assertFalse(body.contains("These sessions now list no approved course"), body);
    }

    @Test
    void approvingAMentorWhoIsAlreadyApproved_sendsNothing() throws Exception {
        Mentor mia = mentorWithProfile();

        doPost(adminUrl(mia, "approve"), admin, Map.of("standing", "PROFESSIONAL")).andExpect(status().isOk());

        assertEquals(List.of(), emailsTo(mia));
    }

    @Test
    void approvingACourseThatIsAlreadyApproved_sendsNothing() throws Exception {
        Mentor mia = mentorWithProfile();
        long course = approvedCourse(admin, mia, createSubject(admin, uniqueSubject()), "101");
        int before = emailsTo(mia).size();

        doPost("/api/admin/courses/" + course + "/approve", admin, Map.of()).andExpect(status().isOk());

        assertEquals(before, emailsTo(mia).size());
    }

    @Test
    void anAdminActionThatIsRefused_sendsNothing() throws Exception {
        Mentor mia = mentorWithProfile();

        doPost(adminUrl(mia, "refuse"), admin, Map.of("reason", "Too late")).andExpect(status().isConflict());

        assertEquals(List.of(), emailsTo(mia));
    }

    @Test
    void theMentorsOwnActions_sendThemNothing() throws Exception {
        Mentor mia = mentorWithProfile();
        long subjectId = createSubject(admin, uniqueSubject());
        long dropped = approvedCourse(admin, mia, subjectId, "101");
        long cancelled = askForCourse(mia, subjectId, "102");
        int before = emailsTo(mia).size();

        doPost("/api/mentors/courses/" + dropped + "/drop", mia.session(), Map.of("keepBookings", true))
                .andExpect(status().isOk());
        doDelete("/api/mentors/courses/" + cancelled, mia.session()).andExpect(status().is2xxSuccessful());

        assertEquals(before, emailsTo(mia).size());
    }

    @Test
    void sendingARefusedProfileAgain_sendsNothing() throws Exception {
        Mentor mia = waitingMentor(PROFESSIONAL);
        doPost(adminUrl(mia, "refuse"), admin, Map.of("reason", "Add your company")).andExpect(status().isOk());
        int before = emailsTo(mia).size();
        Map<String, Object> again = new HashMap<>(PROFESSIONAL);
        again.put("refusalReasonSeen", "Add your company");

        doPut("/api/mentors/profile", mia.session(), again).andExpect(status().is2xxSuccessful());

        assertEquals(before, emailsTo(mia).size());
    }

    @Test
    void anAdminActingOnAStalePage_sendsNothing() throws Exception {
        Mentor mia = waitingMentor(PROFESSIONAL);

        doPost(adminUrl(mia, "approve"), admin, Map.of("standing", "STUDENT")).andExpect(status().isConflict());

        assertEquals(List.of(), emailsTo(mia));
    }

    @Test
    void aCourseDecisionThatIsRefused_sendsNothing() throws Exception {
        Mentor mia = mentorWithProfile();
        long subjectId = createSubject(admin, uniqueSubject());
        long approved = approvedCourse(admin, mia, subjectId, "101");
        long waiting = askForCourse(mia, subjectId, "102");
        int before = emailsTo(mia).size();

        doPost("/api/admin/courses/" + approved + "/refuse", admin, Map.of("reason", "Too late"))
                .andExpect(status().isConflict());
        doPost("/api/admin/courses/" + waiting + "/withdraw", admin, Map.of("reason", "Never approved"))
                .andExpect(status().isConflict());

        assertEquals(before, emailsTo(mia).size());
    }

    @Test
    void removingAMentor_emailsTheMentorAndTheirStudentsEachOnce() throws Exception {
        Mentor mia = mentorWithProfile();
        Session leo = studentWithProfile();
        createBooking(leo, createSlot(mia, Duration.ofDays(7), "IN_PERSON", 2));

        doPost(adminUrl(mia, "remove"), admin, Map.of("reason", "Missed three sessions")).andExpect(status().isOk());

        assertEquals(1, emailsTo(mia).size());
        assertEquals(1, sender.sentTo(leo.email()).size());
    }

    @Test
    void removingAMentorWithNoUpcomingSessions_sendsOneEmailWithNoList() throws Exception {
        Mentor mia = mentorWithProfile();

        doPost(adminUrl(mia, "remove"), admin, Map.of("reason", "Missed three sessions")).andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertEquals(0, sessionLines(emails.get(0)), emails.get(0).body());
    }

    @Test
    void approvingAMentorWithNoCoursesWaiting_leavesOutTheWaitingLine() throws Exception {
        Mentor mia = waitingMentor(PROFESSIONAL);

        doPost(adminUrl(mia, "approve"), admin, Map.of("standing", "PROFESSIONAL")).andExpect(status().isOk());

        List<Email> emails = emailsTo(mia);
        assertEquals(1, emails.size());
        assertFalse(emails.get(0).body().contains("Still waiting"), emails.get(0).body());
    }

    @Test
    void removingAMentor_listsSessionsByStartTime() throws Exception {
        Mentor mia = mentorWithProfile();
        sessionIn(mia, Duration.ofDays(9), "later");
        sessionIn(mia, Duration.ofDays(8), "sooner");

        doPost(adminUrl(mia, "remove"), admin, Map.of("reason", "Missed three sessions")).andExpect(status().isOk());

        String body = last(emailsTo(mia)).body();
        assertTrue(Pattern.compile("Baker Hall sooner\n  [^\n]+Baker Hall later\n").matcher(body).find(), body);
    }

    @Test
    void withdrawingACourse_listsEachSessionOnceInStartOrder_andPausesOneThatListsOnlyAWaitingCourseBesides()
            throws Exception {
        Mentor mia = mentorWithProfile();
        long subjectId = createSubject(admin, uniqueSubject());
        long withdrawn = approvedCourse(admin, mia, subjectId, "101");
        long waiting = askForCourse(mia, subjectId, "102");
        long later = sessionIn(mia, Duration.ofDays(9), "laterGroup");
        long sooner = sessionIn(mia, Duration.ofDays(8), "soonerGroup");
        long task = tutoringTask(withdrawn);
        createBooking(studentWithProfile(), later, task);
        createBooking(studentWithProfile(), later, task);
        createBooking(studentWithProfile(), sooner, task);
        sessionIn(mia, Duration.ofDays(10), "withWaiting", withdrawn, waiting);
        int before = emailsTo(mia).size();

        withdraw(withdrawn, "Students reported missed sessions");

        List<Email> emails = emailsTo(mia);
        assertEquals(before + 1, emails.size());
        String body = last(emails).body();
        assertTrue(Pattern.compile("""
                told:

                  [^\n]+, Baker Hall soonerGroup
                  [^\n]+, Baker Hall laterGroup

                These sessions now list no approved course[^\n]+

                  [^\n]+, Baker Hall withWaiting

                Open""").matcher(body).find(), body);
    }

    @Test
    void theLongestNamesAndReason_fitAndDoNotStopTheWithdrawal() throws Exception {
        Map<String, Object> longNames = new HashMap<>(PROFESSIONAL);
        longNames.put("firstName", "F".repeat(100));
        Mentor mia = waitingMentor(longNames);
        setApproval(mia, "APPROVED", null);
        String subject = (uniqueSubject() + " ").repeat(3).substring(0, 100);
        long course = approvedCourse(admin, mia, createSubject(admin, subject), "ABCDEFGHIJ");
        String reason = "R".repeat(500);
        int before = emailsTo(mia).size();

        withdraw(course, reason);

        List<Email> emails = emailsTo(mia);
        assertEquals(before + 1, emails.size());
        assertEquals("Approval for " + subject + " ABCDEFGHIJ was taken back", last(emails).subject());
        assertTrue(last(emails).body().startsWith("Hi " + "F".repeat(100) + ","), last(emails).body());
        assertTrue(last(emails).body().contains("Reason: " + reason + "\n"), last(emails).body());
    }
}
