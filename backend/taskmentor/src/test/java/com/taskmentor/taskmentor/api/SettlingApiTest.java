package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SettlingApiTest extends HoursTest {

    private long attendanceOf(Session student) throws Exception {
        return body(doGet("/api/attendance/mine", student)).get(0).get("attendanceId").asLong();
    }

    private JsonNode toSettle() throws Exception {
        return body(doGet("/api/admin/attendance", admin).andExpect(status().isOk()));
    }

    private boolean listed(String list, String idField, long id) throws Exception {
        return toSettle().get(list).findValues(idField).stream().anyMatch(value -> value.asLong() == id);
    }

    private ResultActions settle(String path, String decision, String reason) throws Exception {
        return doPost("/api/admin/" + path + "/" + decision, admin, reason == null ? Map.of() : Map.of("reason", reason));
    }

    private long logged(Session... present) throws Exception {
        long slotId = bookedSession(maya, math151Task, present);
        endedRecently(slotId);
        List<Long> bookings = new java.util.ArrayList<>();
        for (Session student : present) {
            bookings.add(bookingOf(student, slotId));
        }
        logHours(maya, slotId, 30, bookings).andExpect(status().isCreated());
        return slotId;
    }

    @Test
    void disputedRows_andRowsUnansweredFor3Days_waitForAnAdmin() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        Session kai = studentWithProfile();
        logged(ana, leo, kai);
        doPost("/api/attendance/" + attendanceOf(ana) + "/dispute", ana, Map.of()).andExpect(status().isOk());
        jdbc.update("UPDATE attendance SET created_at = ? WHERE attendance_id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(4))), attendanceOf(leo));

        assertTrue(listed("rows", "attendanceId", attendanceOf(ana)));
        assertTrue(listed("rows", "attendanceId", attendanceOf(leo)));
        assertFalse(listed("rows", "attendanceId", attendanceOf(kai)));
        settle("attendance/" + attendanceOf(kai), "confirm", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This row is still waiting for the student"));
    }

    @Test
    void anAdminConfirmsOrRejects_andARejectionNeedsAReasonThatTheTutorAndStudentSee() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long slotId = logged(ana, leo);
        doPost("/api/attendance/" + attendanceOf(ana) + "/dispute", ana, Map.of()).andExpect(status().isOk());
        doPost("/api/attendance/" + attendanceOf(leo) + "/dispute", leo, Map.of()).andExpect(status().isOk());

        settle("attendance/" + attendanceOf(ana), "reject", "").andExpect(status().isBadRequest());
        settle("attendance/" + attendanceOf(ana), "reject", "x".repeat(501)).andExpect(status().isBadRequest());
        settle("attendance/" + attendanceOf(ana), "reject", "Not on the room sign-in sheet").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        settle("attendance/" + attendanceOf(leo), "confirm", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADMIN_CONFIRMED"));

        doGet("/api/attendance/mine", ana).andExpect(jsonPath("$[0].reason").value("Not on the room sign-in sheet"));
        JsonNode log = body(changeLog(maya, slotId, 30, List.of(bookingOf(ana, slotId), bookingOf(leo, slotId)), 0)
                .andExpect(status().isOk()));
        JsonNode rejected = log.get("attendees").findParents("status").stream()
                .filter(attendee -> attendee.get("status").asText().equals("REJECTED")).findFirst().orElseThrow();
        assertEquals("Not on the room sign-in sheet", rejected.get("reason").asText());
        assertEquals(List.of("LOGGED", "ADDED", "ADDED", "DISPUTED", "DISPUTED", "REJECTED", "ADMIN_CONFIRMED"), kinds(log));
        assertFalse(listed("rows", "attendanceId", attendanceOf(ana)));
    }

    @Test
    void settledRows_neverChange() throws Exception {
        Session ana = studentWithProfile();
        long slotId = logged(ana);
        doPost("/api/attendance/" + attendanceOf(ana) + "/dispute", ana, Map.of()).andExpect(status().isOk());
        settle("attendance/" + attendanceOf(ana), "reject", "Not there").andExpect(status().isOk());

        settle("attendance/" + attendanceOf(ana), "confirm", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This row is already settled"));
        doPost("/api/attendance/" + attendanceOf(ana) + "/confirm", ana, Map.of()).andExpect(status().isConflict());
        changeLog(maya, slotId, 30, List.of(), 0).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("An admin has settled Sam Student's row, so it stays on the log"));
        settle("attendance/" + Long.MAX_VALUE, "confirm", null).andExpect(status().isNotFound());
        doPost("/api/admin/attendance/" + attendanceOf(ana) + "/confirm", studentWithProfile(), Map.of())
                .andExpect(status().isForbidden());
    }

    @Test
    void aSessionNobodyCameTo_waitsForAnAdminAsOneRow_andIsFixedOnceSettled() throws Exception {
        long booked = logged(studentWithProfile());
        long dropIn = dropInWithCheckIns();
        logDropIn(dropIn, 30, 4).andExpect(status().isCreated());
        long attended = logged(studentWithProfile());
        long bookedLog = body(changeLog(maya, booked, 30, List.of(), 0)).get("hourLogId").asLong();
        long dropInLog = body(changeLog(maya, dropIn, 30, List.of(), 4)).get("hourLogId").asLong();
        long attendedLog = body(changeLog(maya, attended, 30, List.of(createBookingIdOf(attended)), 0)
                .andExpect(status().isOk())).get("hourLogId").asLong();

        assertTrue(listed("sessions", "hourLogId", bookedLog));
        assertTrue(listed("sessions", "hourLogId", dropInLog));
        assertFalse(listed("sessions", "hourLogId", attendedLog));
        settle("hours/" + attendedLog, "confirm", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Students came to this session. Settle their rows instead"));

        settle("hours/" + bookedLog, "reject", "Nobody booked was there").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reason").value("Nobody booked was there"));
        settle("hours/" + dropInLog, "confirm", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADMIN_CONFIRMED"));

        assertFalse(listed("sessions", "hourLogId", bookedLog));
        settle("hours/" + dropInLog, "reject", "Changed my mind").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session is already settled"));
        changeLog(maya, dropIn, 20, List.of(), 4).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("An admin has settled this session, so its log is fixed"));
    }

    @Test
    void anEmptyDropIn_waitsUntilCheckInCloses_beforeAnAdminCanSettleIt() throws Exception {
        long dropIn = dropInWithCheckIns();
        endedAgo(dropIn, Duration.ofMinutes(5));
        long hourLogId = body(logDropIn(dropIn, 30, 0).andExpect(status().isCreated())).get("hourLogId").asLong();

        assertFalse(listed("sessions", "hourLogId", hourLogId));
        settle("hours/" + hourLogId, "confirm", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Check-in is still open for this session"));

        endedAgo(dropIn, Duration.ofMinutes(16));
        assertTrue(listed("sessions", "hourLogId", hourLogId));
        settle("hours/" + hourLogId, "confirm", null).andExpect(status().isOk());
    }

    @Test
    void reasonsOf500Characters_areKept() throws Exception {
        Session ana = studentWithProfile();
        logged(ana);
        doPost("/api/attendance/" + attendanceOf(ana) + "/dispute", ana, Map.of()).andExpect(status().isOk());
        long empty = body(logDropIn(dropInWithCheckIns(), 30, 0)).get("hourLogId").asLong();
        String longest = "x".repeat(500);

        settle("attendance/" + attendanceOf(ana), "reject", longest).andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value(longest));
        settle("hours/" + empty, "reject", longest).andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value(longest));
    }

    @Test
    void aCheckIn_isAlreadyConfirmedByItsStudent() throws Exception {
        Session ana = studentWithProfile();
        dropInWithCheckIns(ana);

        settle("attendance/" + attendanceOf(ana), "reject", "No").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The student already confirmed this row"));
    }
}
