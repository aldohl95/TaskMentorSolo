package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DualRoleApiTest extends IntegrationTest {


    @Test
    void aStudentWhoApplies_becomesAWaitingMentor_andKeepsTheirStudentSide() throws Exception {
        Session leo = studentWithProfile();
        long booked = createBooking(leo, createSlot(mentorWithProfile(), Duration.ofDays(7), "ONLINE", 1));

        doPut("/api/mentors/profile", leo, PEER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.approvalStatus").value("WAITING"));

        doGet("/api/mentors/profile", leo).andExpect(jsonPath("$.standing").value("STUDENT"));
        doPost("/api/auth/login", null, Map.of("email", leo.email(), "password", "password123"))
                .andExpect(jsonPath("$.roles.length()").value(2));
        doGet("/api/students/profile", leo).andExpect(status().isOk());
        doGet("/api/bookings/" + booked, leo).andExpect(jsonPath("$.status").value("BOOKED"));
        createBooking(leo, createSlot(mentorWithProfile(), Duration.ofDays(8), "ONLINE", 1));
    }

    @Test
    void aStudentCanApplyOnlyAsAPeer_butAnAdminCanChangeItAfterApproval() throws Exception {
        Session leo = studentWithProfile();

        doPut("/api/mentors/profile", leo, PROFESSIONAL).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Students apply to mentor as a peer"));
        doGet("/api/mentors/profile", leo).andExpect(status().isNotFound());

        long mentorId = body(doPut("/api/mentors/profile", leo, PEER)).get("mentorId").asLong();
        Session admin = admin();
        doPost("/api/admin/mentors/" + mentorId + "/approve", admin, Map.of("standing", "STUDENT"))
                .andExpect(status().isOk());
        doPut("/api/admin/mentors/" + mentorId + "/standing", admin, Map.of("standing", "PROFESSIONAL"))
                .andExpect(status().isOk());
        doPut("/api/mentors/profile", leo, PROFESSIONAL).andExpect(status().isOk())
                .andExpect(jsonPath("$.standing").value("PROFESSIONAL"));
    }

    @Test
    void aRefusedOrRemovedStudentTutor_keepsBothSides() throws Exception {
        Session admin = admin();
        Session leo = studentWithProfile();
        long mentorId = body(doPut("/api/mentors/profile", leo, PEER)).get("mentorId").asLong();
        doPost("/api/admin/mentors/" + mentorId + "/refuse", admin, Map.of("reason", "Add your major"))
                .andExpect(status().isOk());

        doGet("/api/mentors/profile", leo).andExpect(jsonPath("$.refusalReason").value("Add your major"));
        createBooking(leo, createSlot(mentorWithProfile(), Duration.ofDays(7), "ONLINE", 1));

        Map<String, Object> sentAgain = new HashMap<>(PEER);
        sentAgain.put("refusalReasonSeen", "Add your major");
        doPut("/api/mentors/profile", leo, sentAgain).andExpect(status().isOk());
        doPost("/api/admin/mentors/" + mentorId + "/approve", admin, Map.of("standing", "STUDENT")).andExpect(status().isOk());
        doPost("/api/admin/mentors/" + mentorId + "/remove", admin, Map.of("reason", "Complaints")).andExpect(status().isOk());

        doGet("/api/mentors/profile", leo).andExpect(jsonPath("$.approvalStatus").value("REMOVED"));
        createBooking(leo, createSlot(mentorWithProfile(), Duration.ofDays(8), "ONLINE", 1));
    }

    @Test
    void aMentorWhoSignedUpAsAMentor_stillCannotBook() throws Exception {
        Mentor sam = mentorWithProfile();

        doPut("/api/students/profile", sam.session(), Map.of("firstName", "Sam", "lastName", "Mentor"))
                .andExpect(status().isForbidden());
        doPost("/api/bookings", sam.session(), Map.of("slotId", createSlot(mentorWithProfile(), Duration.ofDays(7),
                "ONLINE", 1))).andExpect(status().isForbidden());
    }

    @Test
    void aStudentTutor_cannotBookOverASessionTheyTeach_evenWithNobodyBooked() throws Exception {
        Mentor leo = approvedStudentTutor();
        Instant threePm = LocalDate.now(CAMPUS).plusWeeks(1).atTime(15, 0).atZone(CAMPUS).toInstant();
        createSlot(leo, threePm, "ONLINE", 3);
        long overlapping = createSlot(mentorWithProfile(), threePm.plus(Duration.ofMinutes(15)), "ONLINE", 1);

        doPost("/api/bookings", leo.session(), Map.of("slotId", overlapping)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", startsWith("You teach at that time (")))
                .andExpect(jsonPath("$.detail", endsWith(", 3:00 PM to 3:30 PM). Cancel that session first")));
        doGet("/api/bookings/student", leo.session()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void aCancelledSessionOrOneThatOnlyTouches_doesNotBlockBooking() throws Exception {
        Mentor leo = approvedStudentTutor();
        Instant tuesday = Instant.now().plus(Duration.ofDays(7));
        long cancelled = createSlot(leo, tuesday, "ONLINE", 3);
        doPost("/api/availability/slots/" + cancelled + "/cancel", leo.session(), Map.of("reason", "Exam"))
                .andExpect(status().isOk());
        createSlot(leo, tuesday.plus(Duration.ofMinutes(30)), "ONLINE", 3);
        createSlot(leo, tuesday.minus(Duration.ofMinutes(30)), "ONLINE", 3);

        createBooking(leo.session(), createSlot(mentorWithProfile(), tuesday, "ONLINE", 1));
    }

    @Test
    void publishingOverOneOfTheirBookings_isRefused_andSavesNothing() throws Exception {
        Mentor leo = approvedStudentTutor();
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(1);
        Instant twoPm = day.atTime(14, 0).atZone(CAMPUS).toInstant();
        createBooking(leo.session(), createSlot(mentorWithProfile(), twoPm, "ONLINE", 1));

        doPost("/api/availability", leo.session(), oneDayOfHours(day, "13:00", "15:00")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", startsWith("You booked a session at that time (")))
                .andExpect(jsonPath("$.detail", containsString(", 2:00 PM to 2:30 PM). Cancel it first")));
        doGet("/api/availability/slots", leo.session()).andExpect(jsonPath("$").isEmpty());

        doPost("/api/availability", leo.session(), oneDayOfHours(day, "14:30", "15:30")).andExpect(status().isCreated());
    }

    @Test
    void admins_seeWhichMentorsAreAlsoStudents() throws Exception {
        Session leo = studentWithProfile();
        long leosId = body(doPut("/api/mentors/profile", leo, PEER)).get("mentorId").asLong();
        long mayasId = waitingMentor(PROFESSIONAL).mentorId();

        String waiting = "/api/admin/mentors?status=WAITING";
        doGet(waiting, admin())
                .andExpect(jsonPath("$[?(@.mentorId == " + leosId + ")].alsoStudent").value(true))
                .andExpect(jsonPath("$[?(@.mentorId == " + mayasId + ")].alsoStudent").value(false));
    }

    @Test
    void aStudentMustSaveTheirStudentProfile_beforeApplying() throws Exception {
        Session newcomer = register("STUDENT");

        doPut("/api/mentors/profile", newcomer, PEER).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Save your student profile before applying to tutor"));
        doPost("/api/auth/login", null, Map.of("email", newcomer.email(), "password", "password123"))
                .andExpect(jsonPath("$.roles.length()").value(1));
    }

    @Test
    void publishing_ignoresCancelledBookings_andHoursThatEndAsABookingStarts() throws Exception {
        Mentor leo = approvedStudentTutor();
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(1);
        long cancelled = createBooking(leo.session(),
                createSlot(mentorWithProfile(), day.atTime(10, 0).atZone(CAMPUS).toInstant(), "ONLINE", 1));
        doPost("/api/bookings/" + cancelled + "/cancel", leo.session(), Map.of()).andExpect(status().isOk());
        createBooking(leo.session(), createSlot(mentorWithProfile(), day.atTime(14, 0).atZone(CAMPUS).toInstant(),
                "ONLINE", 1));

        doPost("/api/availability", leo.session(), oneDayOfHours(day, "10:00", "14:00")).andExpect(status().isCreated());
    }

    @Test
    void aRemovedTutorsSessions_stopBlockingTheirBookings() throws Exception {
        Mentor leo = approvedStudentTutor();
        Instant tuesday = Instant.now().plus(Duration.ofDays(7));
        createSlot(leo, tuesday, "ONLINE", 3);
        doPost("/api/admin/mentors/" + leo.mentorId() + "/remove", admin(), Map.of("reason", "Complaints"))
                .andExpect(status().isOk());

        createBooking(leo.session(), createSlot(mentorWithProfile(), tuesday, "ONLINE", 1));
    }
}
