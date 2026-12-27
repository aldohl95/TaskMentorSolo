package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RemoveMentorApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);
    private static final String REASON = "Three students complained";

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;
    private Mentor mentor;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        mentor = mentorWithProfile();
    }

    private ResultActions remove(Session as, Mentor mentor, String reason) throws Exception {
        return doPost("/api/admin/mentors/" + mentor.mentorId() + "/remove", as, Map.of("reason", reason));
    }

    private ResultActions restore(Session as, Mentor mentor) throws Exception {
        return doPost("/api/admin/mentors/" + mentor.mentorId() + "/restore", as, Map.of());
    }

    private void assertSlot(long slotId, String status, int bookedCount) {
        assertEquals(Map.of("status", status, "booked_count", bookedCount),
                jdbc.queryForMap("SELECT status, booked_count FROM slots WHERE slot_id = ?", slotId));
    }

    private void assertApproval(Mentor mentor, String status, String reason) throws Exception {
        doGet("/api/mentors/profile", mentor.session())
                .andExpect(jsonPath("$.approvalStatus").value(status))
                .andExpect(jsonPath("$.refusalReason").value(reason));
    }

    private ResultActions publishHours() throws Exception {
        LocalDate day = LocalDate.now().plusDays(14);
        return doPost("/api/availability", mentor.session(), Map.of("dayOfWeek", day.getDayOfWeek().name(),
                "startTime", "10:00", "endTime", "10:30", "startDate", day.toString(), "endDate", day.toString(),
                "slotMinutes", 30, "capacity", 1, "mode", "ONLINE", "meetingLink", "https://meet.example.com/abc"));
    }

    @Test
    void removing_cancelsEverySessionThatHasNotStarted_evenInTheLastHour() throws Exception {
        Session sam = studentWithProfile();
        Session ana = studentWithProfile();
        long soon = createSlot(mentor, Duration.ofMinutes(10), "ONLINE", 2);
        long later = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);
        long unbooked = createSlot(mentor, Duration.ofDays(8), "ONLINE", 1);
        long someoneElses = createSlot(mentorWithProfile(), Duration.ofDays(9), "ONLINE", 1);
        createBooking(sam, soon);
        createBooking(ana, soon);
        createBooking(sam, later);
        long samsOther = createBooking(sam, someoneElses);

        remove(admin, mentor, REASON).andExpect(status().isOk())
                .andExpect(jsonPath("$.mentor.approvalStatus").value("REMOVED"));

        assertSlot(soon, "CANCELLED", 0);
        assertSlot(later, "CANCELLED", 0);
        assertSlot(unbooked, "CANCELLED", 0);
        assertSlot(someoneElses, "OPEN", 1);
        for (Session viewer : List.of(ana, mentor.session())) {
            String side = viewer == ana ? "student" : "mentor";
            doGet("/api/bookings/" + side, viewer)
                    .andExpect(jsonPath("$.length()").value(viewer == ana ? 1 : 3))
                    .andExpect(jsonPath("$[?(@.status != 'CANCELLED' || @.cancelledBy != 'ADMIN')]").isEmpty())
                    .andExpect(jsonPath("$[0].cancelledAt").isNotEmpty());
        }
        doGet("/api/bookings/" + samsOther, sam).andExpect(jsonPath("$.status").value("BOOKED"));
    }

    @Test
    void aSessionUnderWay_keepsItsBookingAndContactDetails() throws Exception {
        Session student = studentWithProfile();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long bookingId = createBooking(student, slotId);
        jdbc.update("UPDATE slots SET starts_at = now() - interval '5 minutes', ends_at = now() + interval '25 minutes' "
                + "WHERE slot_id = ?", slotId);

        remove(admin, mentor, REASON).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings").isEmpty());

        assertSlot(slotId, "OPEN", 1);
        doGet("/api/bookings/" + bookingId, student)
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.meetingLink").isNotEmpty())
                .andExpect(jsonPath("$.mentorEmail").value(mentor.session().email()));
    }

    @Test
    void earlierCancellations_keepTheirOwnReason_andAreNotListedToContact() throws Exception {
        Session sam = studentWithProfile();
        Session ana = studentWithProfile();
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 2);
        long cancelledByMentor = createSlot(mentor, Duration.ofDays(8), "ONLINE", 1);
        long samsBooking = createBooking(sam, slotId);
        createBooking(ana, slotId);
        long anasBooking = createBooking(ana, cancelledByMentor);
        doPost("/api/bookings/" + samsBooking + "/cancel", sam, Map.of("reason", "Busy")).andExpect(status().isOk());
        doPost("/api/availability/slots/" + cancelledByMentor + "/cancel", mentor.session(), Map.of("reason", "I am ill"))
                .andExpect(status().isOk());

        remove(admin, mentor, REASON)
                .andExpect(jsonPath("$.cancelledBookings.length()").value(1))
                .andExpect(jsonPath("$.cancelledBookings[0].email").value(ana.email()));

        doGet("/api/bookings/" + samsBooking, sam).andExpect(jsonPath("$.cancelledBy").value("STUDENT"))
                .andExpect(jsonPath("$.cancelReason").value("Busy"));
        doGet("/api/bookings/" + anasBooking, ana).andExpect(jsonPath("$.cancelledBy").value("MENTOR"))
                .andExpect(jsonPath("$.cancelReason").value("I am ill"));
    }

    @Test
    void theAdmin_isToldWhoToContact_soonestSessionFirst() throws Exception {
        Session sam = studentWithProfile();
        Session ana = studentWithProfile();
        Instant start = Instant.now().plus(NEXT_WEEK);
        long later = createSlot(mentor, start.plus(Duration.ofDays(1)), "ONLINE", 1);
        long sooner = createSlot(mentor, start, "ONLINE", 1);
        createBooking(sam, later);
        createBooking(ana, sooner);

        JsonNode contacts = body(remove(admin, mentor, REASON).andExpect(status().isOk())).get("cancelledBookings");

        assertEquals(List.of(ana.email(), sam.email()), contacts.findValuesAsText("email"));
        assertEquals("Sam", contacts.get(0).get("firstName").asText());
        assertEquals("Student", contacts.get(0).get("lastName").asText());
        assertEquals(start.getEpochSecond(),
                OffsetDateTime.parse(contacts.get(0).get("startsAt").asText()).toEpochSecond());
    }

    @Test
    void theReason_reachesTheMentorAndAdmins_butNeverAStudentOrThePublic() throws Exception {
        Session student = studentWithProfile();
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1));
        long taskId = createTask(mentor.session());

        remove(admin, mentor, REASON).andExpect(jsonPath("$.mentor.refusalReason").value(REASON));

        assertApproval(mentor, "REMOVED", REASON);
        doGet("/api/admin/mentors?status=REMOVED", admin)
                .andExpect(jsonPath("$[?(@.mentorId == " + mentor.mentorId() + ")].refusalReason").value(REASON));
        for (String url : List.of("/api/bookings/student", "/api/bookings/" + bookingId, "/api/tasks/" + taskId,
                "/api/mentors/" + mentor.mentorId() + "/slots", "/api/mentors/" + mentor.mentorId() + "/profile",
                "/api/mentors/directory?size=500")) {
            doGet(url, student).andExpect(content().string(not(containsString(REASON))));
        }
        doPost("/api/bookings/" + bookingId + "/cancel", student, Map.of())
                .andExpect(content().string(not(containsString(REASON))));
    }

    @Test
    void aRemovedMentor_isFoundByNoRoute() throws Exception {
        Session student = studentWithProfile();
        long taskId = createTask(mentor.session());
        String listed = "$..[?(@.mentorId == " + mentor.mentorId() + ")]";
        List<String> lists = List.of("/api/mentors/directory?size=500", "/api/mentors/directory?keyword=acme&size=500", "/api/tasks",
                "/api/tasks/category/RESUME_REVIEW", "/api/tasks/mentor/" + mentor.mentorId());
        List<String> pages = List.of("/api/mentors/" + mentor.mentorId() + "/profile",
                "/api/mentors/" + mentor.mentorId() + "/slots", "/api/tasks/" + taskId);
        for (String url : lists) {
            doGet(url, student).andExpect(jsonPath(listed).isNotEmpty());
        }
        for (String url : pages) {
            doGet(url, student).andExpect(status().isOk());
        }

        remove(admin, mentor, REASON).andExpect(status().isOk());

        for (String url : lists) {
            doGet(url, student).andExpect(status().isOk()).andExpect(jsonPath(listed).isEmpty());
        }
        for (String url : pages) {
            doGet(url, student).andExpect(status().isNotFound());
        }
    }

    @Test
    void aRemovedMentor_cannotChangeTasksOrHours() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long taskId = createTask(mentor.session());
        Map<String, Object> task = Map.of("title", "New", "description", "Changed", "duration", 60,
                "category", "CAREER_ADVICE");
        remove(admin, mentor, REASON).andExpect(status().isOk());

        for (ResultActions attempt : List.of(
                doPost("/api/tasks", mentor.session(), task),
                doPut("/api/tasks/" + taskId, mentor.session(), task),
                doDelete("/api/tasks/" + taskId, mentor.session()),
                publishHours(),
                doPost("/api/availability/slots/" + slotId + "/cancel", mentor.session(), Map.of("reason", "I am ill")))) {
            attempt.andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("You've been removed as a mentor"));
        }
        assertEquals("Resume Review",
                jdbc.queryForObject("SELECT title FROM tasks WHERE mentor_id = ?", String.class, mentor.mentorId()));
    }

    @Test
    void taskChangesDuringARemoval_areRefused() throws Exception {
        Map<String, Object> task = Map.of("title", "New", "description", "Changed", "duration", 60,
                "category", "CAREER_ADVICE");
        for (String change : List.of("add", "edit", "delete")) {
            Mentor removed = mentorWithProfile();
            String url = "/api/tasks/" + createTask(removed.session());

            CompletableFuture<Integer> request = duringAnUncommitted(
                    "approval_status = 'REMOVED', refusal_reason = 'Complaints'", removed, () -> switch (change) {
                        case "add" -> doPost("/api/tasks", removed.session(), task);
                        case "edit" -> doPut(url, removed.session(), task);
                        default -> doDelete(url, removed.session());
                    });

            assertEquals(409, request.get(10, TimeUnit.SECONDS), change);
            assertEquals(List.of("Resume Review"), jdbc.queryForList("SELECT title FROM tasks WHERE mentor_id = ?",
                    String.class, removed.mentorId()), change);
        }
    }

    @Test
    void aSessionLeftOpen_cannotBeBookedOnceTheMentorIsRemoved() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        setApproval(mentor, "REMOVED", REASON);

        doPost("/api/bookings", studentWithProfile(), Map.of("slotId", slotId)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This mentor is no longer available"));

        assertSlot(slotId, "OPEN", 0);
    }

    @Test
    void savingTheirProfile_doesNotBringAMentorBack() throws Exception {
        remove(admin, mentor, REASON).andExpect(status().isOk());

        doPut("/api/mentors/profile", mentor.session(), PROFESSIONAL).andExpect(status().isConflict());
        Map<String, Object> reasonSeen = new HashMap<>(PROFESSIONAL);
        reasonSeen.put("refusalReasonSeen", REASON);
        doPut("/api/mentors/profile", mentor.session(), reasonSeen).andExpect(status().isConflict());

        assertApproval(mentor, "REMOVED", REASON);
    }

    @ParameterizedTest
    @CsvSource(value = {"WAITING, NULL", "REFUSED, Who are you?", "REMOVED, The first reason"}, nullValues = "NULL")
    void onlyAnApprovedMentor_canBeRemoved(String status, String reason) throws Exception {
        setApproval(mentor, status, reason);

        remove(admin, mentor, REASON).andExpect(status().isConflict());

        assertApproval(mentor, status, reason);
    }

    @ParameterizedTest
    @CsvSource(value = {"WAITING, NULL", "REFUSED, Who are you?", "APPROVED, NULL"}, nullValues = "NULL")
    void onlyARemovedMentor_canBeRestored(String status, String reason) throws Exception {
        setApproval(mentor, status, reason);

        restore(admin, mentor).andExpect(status().isConflict());

        assertApproval(mentor, status, reason);
    }

    @Test
    void approving_isNotHowARemovedMentorComesBack() throws Exception {
        remove(admin, mentor, REASON).andExpect(status().isOk());

        doPost("/api/admin/mentors/" + mentor.mentorId() + "/approve", admin, Map.of("standing", "PROFESSIONAL"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This mentor was removed. Restore them instead"));

        assertApproval(mentor, "REMOVED", REASON);
    }

    @Test
    void aRestoredMentor_isBackWithTheirTasks_butCancelledSessionsStayCancelled() throws Exception {
        Session student = studentWithProfile();
        long taskId = createTask(mentor.session());
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long bookingId = createBooking(student, slotId);
        remove(admin, mentor, REASON).andExpect(status().isOk());
        Session otherAdmin = admin();

        restore(otherAdmin, mentor).andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("APPROVED"))
                .andExpect(jsonPath("$.refusalReason").isEmpty());

        assertEquals(otherAdmin.userId(), jdbc.queryForObject("SELECT reviewed_by FROM mentors WHERE mentor_id = ?",
                Long.class, mentor.mentorId()));
        doGet("/api/mentors/" + mentor.mentorId() + "/profile", studentWithProfile()).andExpect(status().isOk())
                .andExpect(jsonPath("$.standing").value("PROFESSIONAL"))
                .andExpect(jsonPath("$.tasks[0].taskId").value(taskId));
        assertSlot(slotId, "CANCELLED", 0);
        doGet("/api/bookings/" + bookingId, student).andExpect(jsonPath("$.status").value("CANCELLED"));
        publishHours().andExpect(status().isCreated());
    }

    @Test
    void onlyAdmins_canRemoveOrRestore() throws Exception {
        for (Session someone : List.of(studentWithProfile(), mentor.session(), mentorWithProfile().session())) {
            remove(someone, mentor, REASON).andExpect(status().isForbidden());
            restore(someone, mentor).andExpect(status().isForbidden());
        }
        remove(null, mentor, REASON).andExpect(status().isUnauthorized());
        restore(null, mentor).andExpect(status().isUnauthorized());

        assertApproval(mentor, "APPROVED", null);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "501"})
    void removing_needsAReasonOfAtMost500Characters(String reason) throws Exception {
        remove(admin, mentor, reason.equals("501") ? "x".repeat(501) : reason).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").exists());

        assertApproval(mentor, "APPROVED", null);
        remove(admin, mentor, "x".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void anUnknownMentor_isNotFound() throws Exception {
        Mentor nobody = new Mentor(null, 999_999);
        remove(admin, nobody, REASON).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Mentor not found"));
        restore(admin, nobody).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Mentor not found"));
    }
}
