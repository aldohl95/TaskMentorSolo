package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.email.RecordingEmailSender;
import com.taskmentor.taskmentor.service.EmailOutbox;
import com.taskmentor.taskmentor.util.CampusTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingEmailsApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);

    @Autowired
    private EmailOutbox outbox;

    @Autowired
    private RecordingEmailSender sender;

    private Mentor mentor;

    @BeforeEach
    void fixtures() throws Exception {
        mentor = mentorWithProfile();
    }

    private List<Long> publishOnlineHours(LocalDate day, String from, String to) throws Exception {
        Map<String, Object> hours = new HashMap<>(Map.of("dayOfWeek", day.getDayOfWeek().name(), "startTime", from,
                "endTime", to, "startDate", day.toString(), "endDate", day.toString(), "slotMinutes", 30,
                "capacity", 3, "mode", "ONLINE", "meetingLink", "https://meet.example.com/mia"));
        JsonNode slots = body(doPost("/api/availability", mentor.session(), hours).andExpect(status().isCreated()))
                .get("slots");
        return slots.findValues("slotId").stream().map(JsonNode::asLong).toList();
    }

    private List<Email> emailsTo(Session person) {
        outbox.sendDue(Instant.now());
        return sender.sentTo(person.email());
    }

    @Test
    void aMentorCancellingASession_emailsEachBookedStudentWithTheReason() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 2);
        Session maya = studentWithProfile();
        Session leo = studentWithProfile();
        createBooking(maya, slotId);
        createBooking(leo, slotId);

        doPost("/api/availability/slots/" + slotId + "/cancel", mentor.session(), Map.of("reason", "I am ill"))
                .andExpect(status().isOk());

        for (Session student : List.of(maya, leo)) {
            List<Email> emails = emailsTo(student);
            assertEquals(1, emails.size());
            assertEquals("Mia Mentor cancelled your session", emails.get(0).subject());
            assertTrue(emails.get(0).body().contains("Mia's reason: I am ill"), emails.get(0).body());
        }
        assertEquals(List.of(), emailsTo(mentor.session()));
    }

    @Test
    void shorteningHours_sendsEachStudentOneEmailListingAllTheirCancelledSessions() throws Exception {
        List<Long> slots = publishOnlineHours(LocalDate.now(CAMPUS).plusWeeks(1), "14:00", "17:00");
        Session maya = studentWithProfile();
        Session leo = studentWithProfile();
        List<Long> bookings = List.of(createBooking(maya, slots.get(4)), createBooking(maya, slots.get(5)),
                createBooking(leo, slots.get(5)));

        doPost("/api/availability/slots/" + slots.get(0) + "/shorten", mentor.session(), Map.of("scope", "DAY",
                "startTime", "14:00", "endTime", "16:00", "seenBookingIds", bookings,
                "cancelReason", "Department meeting moved")).andExpect(status().isOk());

        List<Email> toMaya = emailsTo(maya);
        assertEquals(1, toMaya.size());
        assertEquals("Mia Mentor cancelled 2 of your sessions", toMaya.get(0).subject());
        assertTrue(toMaya.get(0).body().contains("Mia's reason: Department meeting moved"), toMaya.get(0).body());
        assertEquals(List.of("Mia Mentor cancelled your session"),
                emailsTo(leo).stream().map(Email::subject).toList());
    }

    @Test
    void movingASession_emailsTheBookedStudentTheOldAndNewTimesAndTheMeetingLink() throws Exception {
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(1);
        long slotId = publishOnlineHours(day, "14:00", "14:30").get(0);
        Session maya = studentWithProfile();
        long booking = createBooking(maya, slotId);

        doPost("/api/availability/slots/" + slotId + "/move", mentor.session(), Map.of("scope", "SESSION",
                "date", day.plusDays(2).toString(), "startTime", "10:00", "seenBookingIds", List.of(booking)))
                .andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("Mia Mentor moved your session", emails.get(0).subject());
        String body = emails.get(0).body();
        assertTrue(body.contains("Was: " + CampusTime.describe(day.atTime(14, 0).atZone(CAMPUS).toInstant(),
                day.atTime(14, 30).atZone(CAMPUS).toInstant(), CAMPUS)), body);
        assertTrue(body.contains("Now: " + CampusTime.describe(day.plusDays(2).atTime(10, 0).atZone(CAMPUS).toInstant(),
                day.plusDays(2).atTime(10, 30).atZone(CAMPUS).toInstant(), CAMPUS)), body);
        assertTrue(body.contains("Meeting link: https://meet.example.com/mia"), body);
        assertTrue(body.contains("Mia's email: " + mentor.session().email()), body);
        assertEquals(List.of(), emailsTo(mentor.session()));
    }

    @Test
    void anAdminRemovingTheMentor_emailsBookedStudentsWithoutTheAdminsReason() throws Exception {
        Session maya = studentWithProfile();
        createBooking(maya, createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1));
        createBooking(maya, createSlot(mentor, NEXT_WEEK.plusDays(1), "ONLINE", 1));

        Session admin = admin();
        doPost("/api/admin/mentors/" + mentor.mentorId() + "/remove", admin, Map.of("reason", "Misconduct report"))
                .andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("Your 2 sessions with Mia Mentor are cancelled", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Mia Mentor is no longer available on TaskMentor."), emails.get(0).body());
        assertFalse(emails.get(0).body().contains("Misconduct"), emails.get(0).body());
        assertEquals(List.of(), emailsTo(admin));
    }

    private record Course(String name, long courseId, long taskId) {
    }

    private Course approvedCourse(Session admin) throws Exception {
        String subject = uniqueSubject();
        long courseId = approvedCourse(admin, mentor, createSubject(admin, subject), "151");
        return new Course(subject + " 151", courseId, tutoringTask(courseId));
    }

    @Test
    void anAdminWithdrawingACourse_emailsItsStudentsWithoutTheAdminsReason() throws Exception {
        Session admin = admin();
        Course course = approvedCourse(admin);
        Session maya = studentWithProfile();
        Session kim = studentWithProfile();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 2);
        createBooking(maya, slotId, course.taskId());
        createBooking(kim, slotId, createTask(mentor.session()));

        doPost("/api/admin/courses/" + course.courseId() + "/withdraw", admin, Map.of("reason", "Two students complained"))
                .andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("Your session with Mia Mentor is cancelled", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains(course.name() + " is no longer offered with Mia Mentor."),
                emails.get(0).body());
        assertFalse(emails.get(0).body().contains("complained"), emails.get(0).body());
        assertEquals(List.of(), emailsTo(kim));
        assertEquals(List.of(), emailsTo(admin));
    }

    @Test
    void aMentorDroppingACourse_emailsItsStudentsWithTheReason() throws Exception {
        Course course = approvedCourse(admin());
        Session maya = studentWithProfile();
        createBooking(maya, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), course.taskId());

        doPost("/api/mentors/courses/" + course.courseId() + "/drop", mentor.session(),
                Map.of("keepBookings", false, "cancelReason", "No longer a TA for it")).andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("Mia Mentor stopped tutoring " + course.name(), emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Mia's reason: No longer a TA for it"), emails.get(0).body());
    }

    @Test
    void aMentorChangingASessionsCourses_emailsOnlyStudentsItNoLongerCovers() throws Exception {
        Session admin = admin();
        Course dropped = approvedCourse(admin);
        Course kept = approvedCourse(admin);
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 2);
        Session maya = studentWithProfile();
        Session kim = studentWithProfile();
        long mayas = createBooking(maya, slotId, dropped.taskId());
        createBooking(kim, slotId, kept.taskId());

        Map<String, Object> change = new HashMap<>(Map.of("scope", "SESSION", "courseIds", List.of(kept.courseId()),
                "seenBookingIds", List.of(mayas), "cancelReason", "This session is now for one course"));
        doPut("/api/availability/slots/" + slotId + "/topics", mentor.session(), change).andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("Mia Mentor changed what your session covers", emails.get(0).subject());
        assertTrue(emails.get(0).body().contains("Mia's reason: This session is now for one course"), emails.get(0).body());
        assertEquals(List.of(), emailsTo(kim));
    }

    private long book(Session student, long slotId, Map<String, Object> details) throws Exception {
        Map<String, Object> request = new HashMap<>(details);
        request.put("slotId", slotId);
        return body(doPost("/api/bookings", student, request).andExpect(status().isCreated())).get("bookingId").asLong();
    }

    private List<String> subjectsTo(Session person) {
        return emailsTo(person).stream().map(Email::subject).toList();
    }

    @Test
    void booking_emailsTheStudentAConfirmation_andTheMentorWhoBookedAndWhy() throws Exception {
        Session maya = studentWithProfile();
        String collegeId = body(doGet("/api/students/profile", maya)).get("collegeId").asText();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);

        book(maya, slotId, Map.of("taskId", createTask(mentor.session()), "studentMsg", "It's two pages"));

        List<Email> toMaya = emailsTo(maya);
        assertEquals(List.of("You booked a session with Mia Mentor"), toMaya.stream().map(Email::subject).toList());
        String confirmation = toMaya.get(0).body();
        for (String line : List.of("Topic: Resume Review", "Meeting link: https://meet.example.com/abc",
                "Mia's email: " + mentor.session().email(), "You can cancel until ")) {
            assertTrue(confirmation.contains(line), confirmation);
        }
        List<Email> toMia = emailsTo(mentor.session());
        assertEquals(List.of("Sam Student booked a session with you"), toMia.stream().map(Email::subject).toList());
        String booked = toMia.get(0).body();
        for (String line : List.of("Topic: Resume Review", "Sam's email: " + maya.email(), "Sam's message: It's two pages")) {
            assertTrue(booked.contains(line), booked);
        }
        assertFalse((confirmation + booked).contains(collegeId), "a college ID was emailed");
    }

    @Test
    void theConfirmation_givesTheLastMomentToCancel_orSaysItHasPassed() throws Exception {
        Instant startsAt = Instant.now().plus(NEXT_WEEK);
        Session maya = studentWithProfile();
        Session leo = studentWithProfile();

        book(maya, createSlot(mentor, startsAt, "IN_PERSON", 1), Map.of());
        book(leo, createSlot(mentor, Duration.ofMinutes(90), "IN_PERSON", 1), Map.of());

        String inTime = emailsTo(maya).get(0).body();
        assertTrue(inTime.contains("You can cancel until " + CampusTime.describe(startsAt.minus(Duration.ofHours(2)), CAMPUS)), inTime);
        String tooLate = emailsTo(leo).get(0).body();
        assertTrue(tooLate.contains("It's too late to cancel in TaskMentor"), tooLate);
    }

    @Test
    void aConfirmationIsNotSentOnceTheSessionHasStarted_butTheMentorsEmailStillIs() throws Exception {
        Instant startsAt = Instant.now().plus(Duration.ofHours(3));
        Session maya = studentWithProfile();
        book(maya, createSlot(mentor, startsAt, "ONLINE", 1), Map.of());

        outbox.sendDue(startsAt);

        assertEquals(List.of(), sender.sentTo(maya.email()));
        assertEquals(List.of("Sam Student booked a session with you"),
                sender.sentTo(mentor.session().email()).stream().map(Email::subject).toList());
    }

    @Test
    void aRefusedBooking_emailsNobody() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        createBooking(studentWithProfile(), slotId);
        Session late = studentWithProfile();

        doPost("/api/bookings", late, Map.of("slotId", slotId)).andExpect(status().isConflict());

        assertEquals(List.of(), emailsTo(late));
        assertEquals(List.of(), emailsTo(mentor.session()));
    }

    @Test
    void aStudentCancellingTheirOwnBooking_emailsTheMentorOnce_andTheStudentNothing() throws Exception {
        Session maya = studentWithProfile();
        long booking = createBooking(maya, createSlot(mentor, NEXT_WEEK, "ONLINE", 1));

        doPost("/api/bookings/" + booking + "/cancel", maya, Map.of("reason", "I have an exam")).andExpect(status().isOk());
        doPost("/api/bookings/" + booking + "/cancel", maya, Map.of("reason", "Again")).andExpect(status().isOk());

        assertEquals(List.of(), emailsTo(maya));
        List<Email> toMia = emailsTo(mentor.session());
        assertEquals(List.of("Sam Student cancelled their session with you"), toMia.stream().map(Email::subject).toList());
        assertTrue(toMia.get(0).body().contains("Reason: I have an exam"), toMia.get(0).body());
        assertFalse(toMia.get(0).body().contains(maya.email()), toMia.get(0).body());
    }

    @Test
    void aConfirmationNotSentYet_isDroppedWhenTheBookingIsCancelledOrMoved() throws Exception {
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(1);
        List<Long> slots = publishOnlineHours(day, "14:00", "15:30");
        Session cancelsIt = studentWithProfile();
        Session isCancelled = studentWithProfile();
        Session isMoved = studentWithProfile();
        long own = book(cancelsIt, slots.get(0), Map.of());
        book(isCancelled, slots.get(1), Map.of());
        long moved = book(isMoved, slots.get(2), Map.of());

        doPost("/api/bookings/" + own + "/cancel", cancelsIt, Map.of()).andExpect(status().isOk());
        doPost("/api/availability/slots/" + slots.get(1) + "/cancel", mentor.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());
        doPost("/api/availability/slots/" + slots.get(2) + "/move", mentor.session(), Map.of("scope", "SESSION",
                "date", day.plusDays(1).toString(), "startTime", "14:00", "seenBookingIds", List.of(moved)))
                .andExpect(status().isOk());

        assertEquals(List.of(), subjectsTo(cancelsIt));
        assertEquals(List.of("Mia Mentor cancelled your session"), subjectsTo(isCancelled));
        assertEquals(List.of("Mia Mentor moved your session"), subjectsTo(isMoved));
    }

    @Test
    void theLongestSubject_fitsAndDoesNotStopTheChange() throws Exception {
        Map<String, Object> longNames = new HashMap<>(PROFESSIONAL);
        longNames.put("firstName", "F".repeat(100));
        longNames.put("lastName", "L".repeat(100));
        doPut("/api/mentors/profile", mentor.session(), longNames).andExpect(status().isOk());
        Session admin = admin();
        String subject = (uniqueSubject() + " ").repeat(3).substring(0, 100);
        long courseId = approvedCourse(admin, mentor, createSubject(admin, subject), "ABCDEFGHIJ");
        Session maya = studentWithProfile();
        createBooking(maya, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), tutoringTask(courseId));

        doPost("/api/mentors/courses/" + courseId + "/drop", mentor.session(),
                Map.of("keepBookings", false, "cancelReason", "No longer a TA for it")).andExpect(status().isOk());

        List<Email> emails = emailsTo(maya);
        assertEquals(1, emails.size());
        assertEquals("F".repeat(100) + " " + "L".repeat(100) + " stopped tutoring " + subject + " ABCDEFGHIJ",
                emails.get(0).subject());
    }
}
