package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConfirmingApiTest extends HoursTest {

    private JsonNode onlyRow(Session student) throws Exception {
        JsonNode rows = body(doGet("/api/attendance/mine", student).andExpect(status().isOk()));
        assertEquals(1, rows.size());
        return rows.get(0);
    }

    private ResultActions answer(Session student, long attendanceId, String answer) throws Exception {
        return doPost("/api/attendance/" + attendanceId + "/" + answer, student, Map.of());
    }

    private long loggedWith(int minutes, Session... present) throws Exception {
        long slotId = bookedSession(maya, math151Task, present);
        endedRecently(slotId);
        List<Long> bookings = new java.util.ArrayList<>();
        for (Session student : present) {
            bookings.add(bookingOf(student, slotId));
        }
        logHours(maya, slotId, minutes, bookings).andExpect(status().isCreated());
        return slotId;
    }

    @Test
    void eachStudentConfirmsTheirOwnRow_orSaysTheyWerentThere() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long slotId = loggedWith(25, ana, leo);

        JsonNode anas = onlyRow(ana);
        assertEquals(slotId, anas.get("slotId").asLong());
        assertEquals(25, anas.get("minutes").asInt());
        assertEquals("Mia Mentor", anas.get("mentorName").asText());
        assertEquals("WAITING", anas.get("status").asText());

        answer(ana, anas.get("attendanceId").asLong(), "confirm").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.waitingForAdmin").value(false));
        answer(leo, onlyRow(leo).get("attendanceId").asLong(), "dispute").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISPUTED"))
                .andExpect(jsonPath("$.waitingForAdmin").value(true));

        JsonNode log = body(changeLog(maya, slotId, 25, List.of(bookingOf(ana, slotId), bookingOf(leo, slotId)), 0));
        assertEquals(List.of("LOGGED", "ADDED", "ADDED", "CONFIRMED", "DISPUTED"), kinds(log));
    }

    @Test
    void aStudentAnswersOnlyTheirOwnWaitingRow_once() throws Exception {
        Session ana = studentWithProfile();
        loggedWith(30, ana);
        long anas = onlyRow(ana).get("attendanceId").asLong();

        answer(studentWithProfile(), anas, "confirm").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Attendance not found"));
        answer(maya.session(), anas, "confirm").andExpect(status().isForbidden());
        answer(ana, anas, "confirm").andExpect(status().isOk());
        answer(ana, anas, "dispute").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already answered this"));
    }

    @Test
    void aCheckIn_isAlreadyConfirmed_andHasNoMinutesUntilTheTutorLogs() throws Exception {
        Session ana = studentWithProfile();
        long slotId = dropInWithCheckIns(ana);

        JsonNode row = onlyRow(ana);
        assertEquals("CONFIRMED", row.get("status").asText());
        assertEquals("CHECK_IN", row.get("source").asText());
        assertEquals(true, row.get("minutes").isNull());
        answer(ana, row.get("attendanceId").asLong(), "dispute").andExpect(status().isConflict());

        logDropIn(slotId, 30, 0).andExpect(status().isCreated());
        assertEquals(30, onlyRow(ana).get("minutes").asInt());
    }

    @ParameterizedTest
    @CsvSource({"4319, false", "4321, true"})
    void anUnansweredRow_waitsForAnAdminAfter3Days(int minutesWaiting, boolean waitingForAdmin) throws Exception {
        Session ana = studentWithProfile();
        loggedWith(30, ana);
        jdbc.update("UPDATE attendance SET created_at = ? WHERE attendance_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofMinutes(minutesWaiting))),
                onlyRow(ana).get("attendanceId").asLong());

        assertEquals(waitingForAdmin, onlyRow(ana).get("waitingForAdmin").asBoolean());
    }

    @Test
    void afterAConfirmation_theMinutesAreFixed_andOnlyUnconfirmedRowsCanBeRemoved() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        Session kai = studentWithProfile();
        long slotId = bookedSession(maya, math151Task, ana, leo, kai);
        endedAgo(slotId, Duration.ofHours(1));
        logHours(maya, slotId, 30, List.of(bookingOf(ana, slotId), bookingOf(leo, slotId))).andExpect(status().isCreated());
        answer(ana, onlyRow(ana).get("attendanceId").asLong(), "confirm").andExpect(status().isOk());
        List<Long> both = List.of(bookingOf(ana, slotId), bookingOf(leo, slotId));

        changeLog(maya, slotId, 20, both, 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A student has confirmed this log, so the minutes are fixed"));
        changeLog(maya, slotId, 30, List.of(bookingOf(ana, slotId), bookingOf(leo, slotId), bookingOf(kai, slotId)), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A student has confirmed this log, so nobody can be added"));
        changeLog(maya, slotId, 30, List.of(bookingOf(leo, slotId)), 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Sam Student has already confirmed, so they stay on the log"));

        changeLog(maya, slotId, 30, List.of(bookingOf(ana, slotId)), 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.attendees.length()").value(1));
        doGet("/api/attendance/mine", leo).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void aDisputedRow_staysOnTheLogForAnAdminToDecide() throws Exception {
        Session ana = studentWithProfile();
        long slotId = loggedWith(30, ana);
        answer(ana, onlyRow(ana).get("attendanceId").asLong(), "dispute").andExpect(status().isOk());

        changeLog(maya, slotId, 30, List.of(), 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Sam Student said they weren't there, so an admin will decide"));
        assertEquals("DISPUTED", onlyRow(ana).get("status").asText());
    }
}
