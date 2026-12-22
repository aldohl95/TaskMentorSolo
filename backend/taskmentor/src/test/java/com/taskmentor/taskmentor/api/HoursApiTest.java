package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HoursApiTest extends HoursTest {

    @Test
    void theTutorLogsABookedSession_andOnlyStudentsMarkedPresentGetAWaitingRow() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long slotId = bookedSession(maya, math151Task, ana, leo);
        endedAgo(slotId, Duration.ofHours(1));

        JsonNode log = body(logHours(maya, slotId, 25, List.of(bookingOf(ana, slotId))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.slotId").value(slotId))
                .andExpect(jsonPath("$.minutes").value(25))
                .andExpect(jsonPath("$.walkIns").value(0)));

        JsonNode attendees = log.get("attendees");
        assertEquals(1, attendees.size());
        assertEquals(bookingOf(ana, slotId), attendees.get(0).get("bookingId").asLong());
        assertEquals("Sam Student", attendees.get(0).get("studentName").asText());
        assertEquals("WAITING", attendees.get(0).get("status").asText());
    }

    @ParameterizedTest
    @CsvSource({"-1, 409", "10079, 201", "10081, 409"})
    void logging_opensWhenTheSessionEnds_andCloses7DaysLater(int minutesSinceEnd, int expected) throws Exception {
        long slotId = bookedSession(maya, math151Task, studentWithProfile());
        endedAgo(slotId, Duration.ofMinutes(minutesSinceEnd));

        assertEquals(expected, logHours(maya, slotId, 30, List.of()).andReturn().getResponse().getStatus());
    }

    @ParameterizedTest
    @CsvSource({"0, 400", "31, 400", "30, 201", "1, 201"})
    void theMinutes_runFromOneUpToTheSessionsLength(int minutes, int expected) throws Exception {
        long slotId = bookedSession(maya, math151Task, studentWithProfile());
        endedAgo(slotId, Duration.ofHours(1));

        assertEquals(expected, logHours(maya, slotId, minutes, List.of()).andReturn().getResponse().getStatus());
    }

    @Test
    void onlyTheSessionsTutor_logsIt_andOnlyOnce() throws Exception {
        long slotId = bookedSession(maya, math151Task, studentWithProfile());
        endedAgo(slotId, Duration.ofHours(1));

        logHours(mentorWithProfile(), slotId, 30, List.of()).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Session not found"));
        logHours(maya, Long.MAX_VALUE, 30, List.of()).andExpect(status().isNotFound());
        logHours(maya, slotId, 30, List.of()).andExpect(status().isCreated());
        logHours(maya, slotId, 20, List.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already logged this session. Change the log instead"));
    }

    @Test
    void onlySessionsWithATutoringBooking_canBeLogged() throws Exception {
        Session ana = studentWithProfile();
        long resumeReview = bookedSession(maya, createTask(maya.session()), ana);
        long nobodyBooked = laterSession(maya);
        long cancelled = bookedSession(maya, math151Task, studentWithProfile());
        doPost("/api/availability/slots/" + cancelled + "/cancel", maya.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());
        endedAgo(resumeReview, Duration.ofHours(1));
        endedAgo(nobodyBooked, Duration.ofHours(2));
        endedAgo(cancelled, Duration.ofHours(3));

        logHours(maya, resumeReview, 30, List.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Only tutoring sessions that were booked can be logged"));
        logHours(maya, nobodyBooked, 30, List.of()).andExpect(status().isConflict());
        logHours(maya, cancelled, 30, List.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));
    }

    @Test
    void onlyThisSessionsTutoringBookings_canBeMarkedPresent_andWalkInsAreForDropInsOnly() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long slotId = bookedSession(maya, math151Task, ana);
        createBooking(leo, slotId, createTask(maya.session()));
        long other = bookedSession(maya, math151Task, studentWithProfile());
        endedAgo(slotId, Duration.ofHours(1));

        for (long bookingId : List.of(bookingOf(leo, slotId), createBookingIdOf(other), Long.MAX_VALUE)) {
            logHours(maya, slotId, 30, List.of(bookingId)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Only students who booked tutoring in this session can be marked present"));
        }
        doPost("/api/availability/slots/" + slotId + "/hours", maya.session(),
                Map.of("minutes", 30, "presentBookingIds", List.of(), "walkIns", 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Walk-ins are counted only at drop-ins"));
        logHours(maya, slotId, 30, List.of()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.attendees").isEmpty());
    }

    @Test
    void aDropInsAttendees_areItsCheckIns_plusAHeadcountOfWalkIns() throws Exception {
        long slotId = dropInWithCheckIns(studentWithProfile(), studentWithProfile());

        JsonNode log = body(logDropIn(slotId, 30, 3).andExpect(status().isCreated())
                .andExpect(jsonPath("$.walkIns").value(3)));

        assertEquals(2, log.get("attendees").size());
        for (JsonNode attendee : log.get("attendees")) {
            assertEquals("CHECK_IN", attendee.get("source").asText());
            assertEquals("CONFIRMED", attendee.get("status").asText());
            assertTrue(attendee.get("bookingId").isNull());
        }
    }

    @Test
    void aDropInNobodyCheckedInto_canStillBeLogged_butNobodyCanBeMarkedPresent() throws Exception {
        long slotId = dropInWithCheckIns();

        logDropIn(slotId, 30, -1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Walk-ins can't be negative"));
        logHours(maya, slotId, 30, List.of(1L)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only students who booked tutoring in this session can be marked present"));
        logDropIn(slotId, 30, 0).andExpect(status().isCreated()).andExpect(jsonPath("$.attendees").isEmpty());
    }

    @Test
    void beforeAnyConfirmation_theTutorChangesTheMinutesAndWhoCame_andEveryChangeIsRecorded() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long slotId = bookedSession(maya, math151Task, ana, leo);
        endedAgo(slotId, Duration.ofHours(1));
        logHours(maya, slotId, 20, List.of(bookingOf(ana, slotId))).andExpect(status().isCreated());

        JsonNode log = body(changeLog(maya, slotId, 30, List.of(bookingOf(leo, slotId)), 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").value(30)));

        assertEquals(List.of(bookingOf(leo, slotId)), log.get("attendees").findValues("bookingId").stream()
                .map(JsonNode::asLong).toList());
        assertEquals(List.of("LOGGED", "ADDED", "MINUTES", "ADDED", "REMOVED"), kinds(log));
        JsonNode minutes = log.get("changes").get(2);
        assertEquals(20, minutes.get("oldValue").asInt());
        assertEquals(30, minutes.get("newValue").asInt());
    }

    @Test
    void aDropInsMinutesAndWalkIns_changeUntilDay7_evenAfterCheckIns() throws Exception {
        long slotId = dropInWithCheckIns(studentWithProfile());
        logDropIn(slotId, 30, 0).andExpect(status().isCreated());

        JsonNode log = body(changeLog(maya, slotId, 25, List.of(), 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.minutes").value(25)).andExpect(jsonPath("$.walkIns").value(2))
                .andExpect(jsonPath("$.attendees.length()").value(1)));
        assertEquals(List.of("LOGGED", "MINUTES", "WALK_INS"), kinds(log));

        endedAgo(slotId, Duration.ofDays(7).plusMinutes(1));
        changeLog(maya, slotId, 20, List.of(), 2).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Logging closes 7 days after a session ends"));
    }

    @Test
    void onlyALoggedSession_canBeChanged_andOnlyByItsTutor() throws Exception {
        long slotId = bookedSession(maya, math151Task, studentWithProfile());
        endedAgo(slotId, Duration.ofHours(1));

        changeLog(maya, slotId, 30, List.of(), 0).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("This session hasn't been logged yet"));
        logHours(maya, slotId, 30, List.of()).andExpect(status().isCreated());
        changeLog(mentorWithProfile(), slotId, 20, List.of(), 0).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Session not found"));
        changeLog(maya, slotId, 31, List.of(), 0).andExpect(status().isBadRequest());
    }

    @Test
    void theTutorSeesTheirEndedSessionsToLog_withTheirTutoringStudentsAndAnyLog() throws Exception {
        Session ana = studentWithProfile();
        long booked = bookedSession(maya, math151Task, ana);
        createBooking(studentWithProfile(), booked, createTask(maya.session()));
        long dropIn = dropInWithCheckIns();
        long tooOld = bookedSession(maya, math151Task, studentWithProfile());
        long upcoming = bookedSession(maya, math151Task, studentWithProfile());
        long resumeOnly = bookedSession(maya, createTask(maya.session()), studentWithProfile());
        Mentor sam = mentorWithProfile();
        long someoneElses = bookedSession(sam, createTask(sam.session()), studentWithProfile());
        endedAgo(booked, Duration.ofMinutes(10));
        endedAgo(tooOld, Duration.ofDays(8));
        endedAgo(resumeOnly, Duration.ofDays(3));
        endedAgo(someoneElses, Duration.ofDays(4));
        logDropIn(dropIn, 25, 2).andExpect(status().isCreated());

        JsonNode sessions = body(doGet("/api/availability/hours", maya.session()).andExpect(status().isOk()));

        assertEquals(List.of(booked, dropIn), sessions.findValues("slotId").stream()
                .filter(JsonNode::isNumber).map(JsonNode::asLong).distinct().toList());
        JsonNode first = sessions.get(0);
        assertEquals(30, first.get("lengthMinutes").asInt());
        assertEquals(1, first.get("students").size());
        assertEquals(bookingOf(ana, booked), first.get("students").get(0).get("bookingId").asLong());
        assertTrue(first.get("log").isNull());
        assertTrue(first.has("logClosesAt"));
        assertEquals(25, sessions.get(1).get("log").get("minutes").asInt());
        assertEquals(List.of("LOGGED", "WALK_INS"), kinds(sessions.get(1).get("log")));
        assertTrue(List.of(upcoming).stream().noneMatch(id -> sessions.findValues("slotId").stream()
                .anyMatch(value -> value.asLong() == id)));
    }

    @Test
    void aLoggedSessionStaysOnTheList_whileAnyRowIsUndecided_orWasDecidedInTheLast7Days() throws Exception {
        Session ana = studentWithProfile();
        Session leo = studentWithProfile();
        long decided = bookedSession(maya, math151Task, ana);
        long settledLongAgo = bookedSession(maya, math151Task, leo);
        endedRecently(decided);
        endedRecently(settledLongAgo);
        logHours(maya, decided, 30, List.of(bookingOf(ana, decided))).andExpect(status().isCreated());
        logHours(maya, settledLongAgo, 30, List.of(bookingOf(leo, settledLongAgo))).andExpect(status().isCreated());
        jdbc.update("UPDATE attendance SET status = 'REJECTED', reason = 'Not there', decided_at = now() - interval '1 day' "
                + "WHERE slot_id = ?", decided);
        jdbc.update("UPDATE attendance SET status = 'CONFIRMED', decided_at = now() - interval '8 days' WHERE slot_id = ?",
                settledLongAgo);
        endedAgo(decided, Duration.ofDays(10));
        endedAgo(settledLongAgo, Duration.ofDays(11));

        JsonNode sessions = body(doGet("/api/availability/hours", maya.session()));

        assertEquals(1, sessions.size());
        assertEquals(decided, sessions.get(0).get("slotId").asLong());
        assertEquals(false, sessions.get(0).get("open").asBoolean());
        assertEquals("Not there", sessions.get(0).get("log").get("attendees").get(0).get("reason").asText());
    }

    @Test
    void aDropInOnTheList_showsWhoCheckedIn_beforeItIsLogged() throws Exception {
        Session ana = studentWithProfile();
        long dropIn = dropInWithCheckIns(ana);

        JsonNode session = body(doGet("/api/availability/hours", maya.session())).get(0);

        assertEquals(dropIn, session.get("slotId").asLong());
        assertEquals(true, session.get("open").asBoolean());
        assertEquals(List.of("Sam Student"), session.get("checkIns").findValuesAsText("studentName"));
    }

    @Test
    void aSessionAStudentConfirmedRecently_staysOnTheList_afterLoggingCloses() throws Exception {
        Session ana = studentWithProfile();
        long slotId = bookedSession(maya, math151Task, ana);
        endedRecently(slotId);
        logHours(maya, slotId, 30, List.of(bookingOf(ana, slotId))).andExpect(status().isCreated());
        long anas = body(doGet("/api/attendance/mine", ana)).get(0).get("attendanceId").asLong();
        doPost("/api/attendance/" + anas + "/confirm", ana, Map.of()).andExpect(status().isOk());
        endedAgo(slotId, Duration.ofDays(10));

        JsonNode sessions = body(doGet("/api/availability/hours", maya.session()));

        assertEquals(List.of(slotId), sessions.findValues("slotId").stream().filter(JsonNode::isNumber)
                .map(JsonNode::asLong).distinct().toList());
    }
}
