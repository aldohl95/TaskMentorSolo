package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseEndApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);
    private static final String REASON = "Two students complained";

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;
    private Mentor mentor;
    private long subjectId;
    private long courseId;
    private long taskId;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        mentor = mentorWithProfile();
        subjectId = createSubject(admin, uniqueSubject());
        courseId = approvedCourse(admin, mentor, subjectId, "151");
        taskId = tutoringTask(courseId);
    }

    private ResultActions withdraw(Session as, String reason) throws Exception {
        return doPost("/api/admin/courses/" + courseId + "/withdraw", as, Map.of("reason", reason));
    }

    private ResultActions drop(Session as, String cancelReason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("keepBookings", cancelReason == null);
        body.put("cancelReason", cancelReason);
        return doPost("/api/mentors/courses/" + courseId + "/drop", as, body);
    }

    private void assertBooking(Session student, long bookingId, String status, String by, String reason)
            throws Exception {
        doGet("/api/bookings/" + bookingId, student)
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.cancelledBy").value(by))
                .andExpect(jsonPath("$.cancelReason").value(reason))
                .andExpect(jsonPath("$.task.taskId").exists());
    }

    private void assertSlot(long slotId, int bookedCount) {
        assertEquals(Map.of("status", "OPEN", "booked_count", bookedCount),
                jdbc.queryForMap("SELECT status, booked_count FROM slots WHERE slot_id = ?", slotId));
    }

    private void assertCourse(String status, String reason) throws Exception {
        String course = "$[?(@.courseId == " + courseId + ")].";
        doGet("/api/mentors/courses", mentor.session())
                .andExpect(jsonPath(course + "status").value(status))
                .andExpect(jsonPath(course + "reason").value(reason));
    }

    private void assertNobodyCanBookIt() throws Exception {
        long slotId = createSlot(mentor, Duration.ofDays(20), "ONLINE", 1);
        doPost("/api/bookings", studentWithProfile(), Map.of("slotId", slotId, "taskId", taskId))
                .andExpect(status().isConflict());
        doGet("/api/mentors/directory?subjectId=" + subjectId, studentWithProfile()).andExpect(jsonPath("$.tutors").isEmpty());
        doGet("/api/mentors/" + mentor.mentorId() + "/profile", studentWithProfile())
                .andExpect(jsonPath("$.tasks[?(@.taskId == " + taskId + ")]").isEmpty());
    }

    @Test
    void withdrawing_cancelsOnlyThatCoursesBookings_andFreesTheirSeats() throws Exception {
        Session sam = studentWithProfile();
        Session ana = studentWithProfile();
        Session kim = studentWithProfile();
        long resumeReview = createTask(mentor.session());
        long group = createSlot(mentor, NEXT_WEEK, "ONLINE", 4);
        long soon = createSlot(mentor, Duration.ofMinutes(10), "ONLINE", 1);
        long samsTutoring = createBooking(sam, group, taskId);
        long anasTutoring = createBooking(ana, group, taskId);
        long kimsReview = createBooking(kim, group, resumeReview);
        long samsSoon = createBooking(sam, soon, taskId);

        JsonNode contacts = body(withdraw(admin, REASON).andExpect(status().isOk())).get("cancelledBookings");

        assertEquals(List.of(samsSoon, samsTutoring, anasTutoring),
                contacts.findValues("bookingId").stream().map(JsonNode::asLong).toList());
        assertEquals(List.of(sam.email(), sam.email(), ana.email()), contacts.findValuesAsText("email"));
        assertBooking(sam, samsTutoring, "CANCELLED", "ADMIN", null);
        assertBooking(ana, anasTutoring, "CANCELLED", "ADMIN", null);
        assertBooking(sam, samsSoon, "CANCELLED", "ADMIN", null);
        assertBooking(kim, kimsReview, "BOOKED", null, null);
        assertSlot(group, 1);
        assertSlot(soon, 0);
        assertCourse("WITHDRAWN", REASON);
        assertNobodyCanBookIt();
        createBooking(ana, group, resumeReview);
    }

    @Test
    void aTutoringSessionUnderWay_keepsItsBooking_whoeverEndsTheCourse() throws Exception {
        Session student = studentWithProfile();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long bookingId = createBooking(student, slotId, taskId);
        jdbc.update("UPDATE slots SET starts_at = now() - interval '5 minutes', ends_at = now() + interval '25 minutes' "
                + "WHERE slot_id = ?", slotId);

        drop(mentor.session(), "Too busy").andExpect(jsonPath("$.cancelledBookings").value(0));
        assertBooking(student, bookingId, "BOOKED", null, null);
        withdraw(admin, REASON).andExpect(jsonPath("$.cancelledBookings").isEmpty());

        assertBooking(student, bookingId, "BOOKED", null, null);
        assertSlot(slotId, 1);
    }

    @Test
    void theWithdrawalReason_neverReachesStudents() throws Exception {
        Session student = studentWithProfile();
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), taskId);

        withdraw(admin, REASON).andExpect(status().isOk());

        for (String url : List.of("/api/bookings/student", "/api/bookings/" + bookingId, "/api/mentors/directory?subjectId=" + subjectId,
                "/api/mentors/" + mentor.mentorId() + "/profile", "/api/subjects/tutored", "/api/tasks")) {
            doGet(url, student).andExpect(status().isOk()).andExpect(content().string(not(containsString(REASON))));
        }
    }

    @Test
    void droppingAndKeeping_letsBookedSessionsGoAhead() throws Exception {
        Session student = studentWithProfile();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 2);
        long bookingId = createBooking(student, slotId, taskId);
        doGet("/api/mentors/courses", mentor.session()).andExpect(jsonPath("$[0].upcomingBookings").value(1));

        drop(mentor.session(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings").value(0))
                .andExpect(jsonPath("$.keptBookings").value(1));

        assertBooking(student, bookingId, "BOOKED", null, null);
        assertSlot(slotId, 1);
        doGet("/api/mentors/courses", mentor.session()).andExpect(jsonPath("$").isEmpty());
        assertNobodyCanBookIt();
    }

    @Test
    void droppingACourseBookedMeanwhile_asksWhatToDoWithTheBookings() throws Exception {
        Session student = studentWithProfile();
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), taskId);

        doPost("/api/mentors/courses/" + courseId + "/drop", mentor.session(), Map.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Students have booked this course. Keep or cancel their bookings"));

        assertCourse("APPROVED", null);
        assertBooking(student, bookingId, "BOOKED", null, null);
        doPost("/api/bookings/" + bookingId + "/cancel", student, Map.of()).andExpect(status().isOk());
        doPost("/api/mentors/courses/" + courseId + "/drop", mentor.session(), Map.of()).andExpect(status().isOk());
    }

    @Test
    void anAdminCanWithdrawADroppedCourse_whoseBookingsWereKept() throws Exception {
        Session student = studentWithProfile();
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), taskId);
        String courses = "$[?(@.mentorId == " + mentor.mentorId() + ")].courses[*]";
        drop(mentor.session(), null).andExpect(status().isOk());
        doGet("/api/admin/mentors?status=APPROVED", admin).andExpect(jsonPath(courses + ".status").value("DROPPED"));

        withdraw(admin, REASON).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings[0].bookingId").value(bookingId));

        assertBooking(student, bookingId, "CANCELLED", "ADMIN", null);
        assertCourse("WITHDRAWN", REASON);
        doGet("/api/admin/mentors?status=APPROVED", admin).andExpect(jsonPath(courses).isEmpty());
    }

    @Test
    void aRequestThatWasOnlyCancelled_cannotBeWithdrawn() throws Exception {
        long neverApproved = askForCourse(mentor, subjectId, "200");
        doDelete("/api/mentors/courses/" + neverApproved, mentor.session()).andExpect(status().isNoContent());

        doPost("/api/admin/courses/" + neverApproved + "/withdraw", admin, Map.of("reason", REASON))
                .andExpect(status().isConflict());
        doGet("/api/admin/mentors?status=APPROVED", admin).andExpect(
                jsonPath("$[?(@.mentorId == " + mentor.mentorId() + ")].courses[*].number").value("151"));
    }

    @Test
    void droppingAndCancelling_givesStudentsTheReason_andKeepsTheLastHour() throws Exception {
        Session student = studentWithProfile();
        long nextWeek = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long tooSoon = createSlot(mentor, Duration.ofMinutes(59), "ONLINE", 1);
        long justInTime = createSlot(mentor, Duration.ofMinutes(91), "ONLINE", 1);
        long later = createBooking(student, nextWeek, taskId);
        long kept = createBooking(student, tooSoon, taskId);
        long inTime = createBooking(student, justInTime, taskId);

        drop(mentor.session(), "I am too busy").andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings").value(2))
                .andExpect(jsonPath("$.keptBookings").value(1));

        assertBooking(student, later, "CANCELLED", "MENTOR", "I am too busy");
        assertBooking(student, inTime, "CANCELLED", "MENTOR", "I am too busy");
        assertBooking(student, kept, "BOOKED", null, null);
        assertSlot(nextWeek, 0);
        assertSlot(tooSoon, 1);
        assertNobodyCanBookIt();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "501"})
    void cancellingBookings_needsAReason_whoeverDoesIt(String reason) throws Exception {
        String typed = reason.equals("501") ? "x".repeat(501) : reason;

        drop(mentor.session(), typed).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.cancelReason").exists());
        withdraw(admin, typed).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.reason").exists());

        assertCourse("APPROVED", null);
        withdraw(admin, "x".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void aCourseApprovedAgain_bringsBackTheSameTask() throws Exception {
        doPut("/api/tasks/" + taskId, mentor.session(), Map.of("title", "x", "description", "Bring your homework",
                "duration", 45, "category", "TUTORING")).andExpect(status().isOk());
        withdraw(admin, REASON).andExpect(status().isOk());

        assertEquals(courseId, approvedCourse(admin, mentor, subjectId, "151"));

        assertCourse("APPROVED", null);
        doGet("/api/tasks/" + taskId, mentor.session()).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Bring your homework"));
        drop(mentor.session(), null).andExpect(status().isOk());
        assertEquals(courseId, approvedCourse(admin, mentor, subjectId, "151"));
        assertEquals(taskId, tutoringTask(courseId));
    }

    @Test
    void onlyApprovedCourses_canEnd_andOnlyByTheirMentorOrAnAdmin() throws Exception {
        withdraw(mentor.session(), REASON).andExpect(status().isForbidden());
        drop(studentWithProfile(), null).andExpect(status().isForbidden());
        drop(mentorWithProfile().session(), null).andExpect(status().isNotFound());
        assertCourse("APPROVED", null);

        withdraw(admin, REASON).andExpect(status().isOk());

        withdraw(admin, "Again").andExpect(status().isConflict());
        drop(mentor.session(), null).andExpect(status().isConflict());
        assertCourse("WITHDRAWN", REASON);
    }

    @Test
    void aRemovedMentor_keepsTheirCourses_forWhenTheyAreRestored() throws Exception {
        doPost("/api/admin/mentors/" + mentor.mentorId() + "/remove", admin, Map.of("reason", REASON))
                .andExpect(status().isOk());

        drop(mentor.session(), null).andExpect(status().isConflict());
        doGet("/api/mentors/directory?subjectId=" + subjectId, studentWithProfile()).andExpect(jsonPath("$.tutors").isEmpty());
        doPost("/api/admin/mentors/" + mentor.mentorId() + "/restore", admin, Map.of()).andExpect(status().isOk());

        doGet("/api/mentors/directory?subjectId=" + subjectId, studentWithProfile())
                .andExpect(jsonPath("$.tutors[0].mentor.tasks[0].taskId").value(taskId));
    }
}
