package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HoursConcurrencyTest extends HoursTest {

    private long loggedWith(Session student) throws Exception {
        long slotId = bookedSession(maya, math151Task, student);
        endedRecently(slotId);
        logHours(maya, slotId, 30, List.of(bookingOf(student, slotId))).andExpect(status().isCreated());
        return slotId;
    }

    private JsonNode onlyRow(Session student) throws Exception {
        return body(doGet("/api/attendance/mine", student)).get(0);
    }

    @Test
    void aStudentConfirmingWhileTheTutorEdits_waits_andConfirmsTheNewVersion() throws Exception {
        Session ana = studentWithProfile();
        long slotId = loggedWith(ana);
        long anas = onlyRow(ana).get("attendanceId").asLong();

        MockHttpServletResponse confirmed = duringUncommitted(
                () -> doPost("/api/attendance/" + anas + "/confirm", ana, Map.of()),
                new Sql("UPDATE hour_logs SET minutes = 20 WHERE slot_id = ?", slotId)).get();

        assertEquals(200, confirmed.getStatus());
        assertEquals(20, onlyRow(ana).get("minutes").asInt());
        assertEquals("CONFIRMED", onlyRow(ana).get("status").asText());
    }

    @Test
    void theTutorEditingWhileAStudentConfirms_waits_andIsRefused() throws Exception {
        Session ana = studentWithProfile();
        long slotId = loggedWith(ana);

        MockHttpServletResponse edit = duringUncommitted(
                () -> changeLog(maya, slotId, 20, List.of(bookingOf(ana, slotId)), 0),
                new Sql("UPDATE hour_logs SET minutes = minutes WHERE slot_id = ?", slotId),
                new Sql("UPDATE attendance SET status = 'CONFIRMED' WHERE slot_id = ?", slotId)).get();

        assertEquals(409, edit.getStatus());
        assertEquals(30, onlyRow(ana).get("minutes").asInt());
    }

    @Test
    void aCheckInWhileTheTutorLogs_isIncludedInTheLog() throws Exception {
        Session ana = studentWithProfile();
        long dropIn = dropInWithCheckIns();
        endedAgo(dropIn, Duration.ofMinutes(5));
        long anasId = jdbc.queryForObject("SELECT student_id FROM students WHERE user_id = ?", Long.class,
                ana.userId());

        MockHttpServletResponse log = duringUncommitted(() -> logDropIn(dropIn, 30, 0),
                new Sql("WITH locked AS (SELECT slot_id FROM slots WHERE slot_id = ? FOR UPDATE) "
                        + "INSERT INTO attendance (slot_id, student_id, source, status, created_at) "
                        + "SELECT slot_id, ?, 'CHECK_IN', 'CONFIRMED', now() FROM locked", dropIn, anasId)).get();

        assertEquals(201, log.getStatus());
        assertEquals(1, objectMapper.readTree(log.getContentAsString()).get("attendees").size());
    }

    private Sql[] theTutorRemovingEveryone(long slotId) {
        return new Sql[] {new Sql("UPDATE hour_logs SET minutes = minutes WHERE slot_id = ?", slotId),
                new Sql("DELETE FROM attendance WHERE slot_id = ?", slotId)};
    }

    @Test
    void aRowTheTutorRemovesWhileTheStudentConfirms_isNotFound() throws Exception {
        Session ana = studentWithProfile();
        long slotId = loggedWith(ana);
        long anas = onlyRow(ana).get("attendanceId").asLong();

        MockHttpServletResponse confirmed = duringUncommitted(
                () -> doPost("/api/attendance/" + anas + "/confirm", ana, Map.of()), theTutorRemovingEveryone(slotId)).get();

        assertEquals(404, confirmed.getStatus());
    }

    @Test
    void aRowTheTutorRemovesWhileAnAdminSettlesIt_isNotFound() throws Exception {
        Session ana = studentWithProfile();
        long slotId = loggedWith(ana);
        long anas = onlyRow(ana).get("attendanceId").asLong();
        jdbc.update("UPDATE attendance SET created_at = now() - interval '4 days' WHERE attendance_id = ?", anas);

        MockHttpServletResponse settled = duringUncommitted(
                () -> doPost("/api/admin/attendance/" + anas + "/confirm", admin, Map.of()),
                theTutorRemovingEveryone(slotId)).get();

        assertEquals(404, settled.getStatus());
    }
}
