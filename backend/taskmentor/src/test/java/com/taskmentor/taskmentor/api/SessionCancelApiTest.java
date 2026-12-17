package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionCancelApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);
    private static final Map<String, String> REASON = Map.of("reason", "I am ill");

    @Autowired
    private JdbcTemplate jdbc;

    private Mentor mentor;

    @BeforeEach
    void fixtures() throws Exception {
        mentor = mentorWithProfile();
    }

    private void startSlotIn(long slotId, Duration untilStart) {
        Instant start = Instant.now().plus(untilStart);
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(start), Timestamp.from(start.plus(Duration.ofMinutes(30))), slotId);
    }

    private ResultActions cancelSession(Session as, long slotId, Object body) throws Exception {
        return doPost("/api/availability/slots/" + slotId + "/cancel", as, body);
    }

    @Test
    void mentorCancel_cancelsTheSessionAndEveryBooking_withTheReason() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 3);
        Session sam = studentWithProfile();
        Session ana = studentWithProfile();
        long samsBooking = createBooking(sam, slotId);
        long anasBooking = createBooking(ana, slotId);

        cancelSession(mentor.session(), slotId, Map.of("reason", "I am ill"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slotId").value(slotId))
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.bookedCount").value(0));

        for (var booking : Map.of(samsBooking, sam, anasBooking, ana).entrySet()) {
            doGet("/api/bookings/" + booking.getKey(), booking.getValue())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                    .andExpect(jsonPath("$.cancelledBy").value("MENTOR"))
                    .andExpect(jsonPath("$.cancelReason").value("I am ill"));
        }
        doGet("/api/bookings/mentor", mentor.session())
                .andExpect(jsonPath("$[*].cancelledBy").value(everyItem(
                        is("MENTOR"))))
                .andExpect(jsonPath("$[*].cancelReason").value(everyItem(
                        is("I am ill"))));
    }

    @Test
    void mentorCancel_needsAReasonOfAtMost500Characters() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);
        createBooking(studentWithProfile(), slotId);

        for (Object body : new Object[] {Map.of(), Map.of("reason", "  "), Map.of("reason", "x".repeat(501))}) {
            cancelSession(mentor.session(), slotId, body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.reason").exists());
        }
        doGet("/api/availability/slots", mentor.session())
                .andExpect(jsonPath("$[0].status").value("OPEN"))
                .andExpect(jsonPath("$[0].bookedCount").value(1));

        cancelSession(mentor.session(), slotId, Map.of("reason", "x".repeat(500))).andExpect(status().isOk());
    }

    @Test
    void mentorCancel_needsAnHoursNotice_andNotAfterTheStart() throws Exception {
        long tooSoon = createSlot(mentor, Duration.ofMinutes(59), "ONLINE", 1);
        long started = createSlot(mentor, Duration.ofMinutes(-5), "ONLINE", 1);
        Mentor other = mentorWithProfile();
        long justInTime = createSlot(other, Duration.ofMinutes(61), "ONLINE", 1);

        cancelSession(mentor.session(), tooSoon, REASON).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Sessions can be cancelled up to 1 hour before they start. Email your students instead"));
        cancelSession(mentor.session(), started, REASON).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session has already started"));
        cancelSession(other.session(), justInTime, REASON).andExpect(status().isOk());
    }

    @Test
    void mentorCancel_twice_keepsTheFirstCancellation() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 2);
        Session sam = studentWithProfile();
        long bookingId = createBooking(sam, slotId);
        cancelSession(mentor.session(), slotId, REASON).andExpect(status().isOk());
        String firstCancelledAt = body(doGet("/api/bookings/" + bookingId, sam)).get("cancelledAt").asText();

        cancelSession(mentor.session(), slotId, Map.of("reason", "Changed my mind"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.bookedCount").value(0));
        doGet("/api/bookings/" + bookingId, sam)
                .andExpect(jsonPath("$.cancelReason").value("I am ill"))
                .andExpect(jsonPath("$.cancelledAt").value(firstCancelledAt));

        startSlotIn(slotId, Duration.ofMinutes(30));
        cancelSession(mentor.session(), slotId, REASON).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void mentorCancel_isOnlyForTheSessionsOwnMentor() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);
        Session student = studentWithProfile();
        createBooking(student, slotId);

        cancelSession(mentorWithProfile().session(), slotId, REASON).andExpect(status().isNotFound());
        cancelSession(register("MENTOR"), slotId, REASON).andExpect(status().isNotFound());
        cancelSession(mentor.session(), 999999, REASON).andExpect(status().isNotFound());
        cancelSession(student, slotId, REASON).andExpect(status().isForbidden());
        cancelSession(null, slotId, REASON).andExpect(status().isUnauthorized());

        doGet("/api/availability/slots", mentor.session())
                .andExpect(jsonPath("$[0].status").value("OPEN"))
                .andExpect(jsonPath("$[0].bookedCount").value(1));
    }

    @Test
    void cancelledSession_freesTheTimeToPublishAgain() throws Exception {
        LocalDate day = LocalDate.now(ZoneId.of("America/Los_Angeles")).plusWeeks(1);
        Map<String, Object> oneSession = Map.of(
                "dayOfWeek", day.getDayOfWeek().name(), "startTime", "14:00", "endTime", "14:30",
                "startDate", day.toString(), "endDate", day.toString(),
                "slotMinutes", 30, "capacity", 1, "mode", "ONLINE", "meetingLink", "https://meet.example.com/a");
        long slotId = body(doPost("/api/availability", mentor.session(), oneSession)
                .andExpect(status().isCreated())).get("slots").get(0).get("slotId").asLong();
        doPost("/api/availability", mentor.session(), oneSession).andExpect(status().isConflict());

        cancelSession(mentor.session(), slotId, REASON).andExpect(status().isOk());

        doPost("/api/availability", mentor.session(), oneSession).andExpect(status().isCreated());
    }
}
