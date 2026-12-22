package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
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
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ShortenHoursApiTest extends IntegrationTest {

    private static final int PER_DAY = 6;
    private static final String REASON = "Department meeting moved";

    @Autowired
    private JdbcTemplate jdbc;

    private final LocalDate firstDay = LocalDate.now(CAMPUS).plusWeeks(1);
    private Mentor maya;

    @BeforeEach
    void fixtures() throws Exception {
        maya = mentorWithProfile();
    }

    private List<Long> publish(Mentor mentor, LocalDate day, String from, String to, int weeks) throws Exception {
        Map<String, Object> hours = new HashMap<>(Map.of("dayOfWeek", day.getDayOfWeek().name(), "startTime", from,
                "endTime", to, "startDate", day.toString(), "endDate", day.plusWeeks(weeks - 1).toString(),
                "slotMinutes", 30, "capacity", 3, "mode", "ONLINE", "meetingLink", "https://meet.example.com/maya"));
        JsonNode slots = body(doPost("/api/availability", mentor.session(), hours).andExpect(status().isCreated()))
                .get("slots");
        return slots.findValues("slotId").stream().map(JsonNode::asLong).toList();
    }

    private List<Long> tuesdays(int weeks) throws Exception {
        return publish(maya, firstDay, "14:00", "17:00", weeks);
    }

    private static long at(List<Long> slots, int week, int index) {
        return slots.get((week - 1) * PER_DAY + index);
    }

    private ResultActions preview(Session as, long slotId, String scope, String from, String to) throws Exception {
        return doGet("/api/availability/slots/" + slotId + "/shorten?scope=" + scope + "&startTime=" + from
                + "&endTime=" + to, as);
    }

    private ResultActions shorten(Session as, long slotId, String scope, String from, String to,
                                  List<Long> seenBookingIds, String reason) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("scope", scope, "startTime", from, "endTime", to,
                "seenBookingIds", seenBookingIds));
        if (reason != null) {
            request.put("cancelReason", reason);
        }
        return doPost("/api/availability/slots/" + slotId + "/shorten", as, request);
    }

    private ResultActions endHours(Session as, long slotId, List<Long> seenBookingIds, String reason) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("seenBookingIds", seenBookingIds));
        if (reason != null) {
            request.put("cancelReason", reason);
        }
        return doPost("/api/availability/slots/" + slotId + "/end-hours", as, request);
    }

    private String slotStatus(long slotId) {
        return jdbc.queryForObject("SELECT status FROM slots WHERE slot_id = ?", String.class, slotId);
    }

    private static List<Long> ids(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonNode::asLong).toList();
    }

    private void startIn(long slotId, Duration untilStart) {
        Instant start = Instant.now().plus(untilStart);
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(start), Timestamp.from(start.plus(Duration.ofMinutes(30))), slotId);
    }

    private LocalDate campusDayOf(long slotId) {
        return jdbc.queryForObject("SELECT starts_at FROM slots WHERE slot_id = ?", Timestamp.class, slotId)
                .toInstant().atZone(CAMPUS).toLocalDate();
    }

    private record Soon(List<Long> slots, String from, String to) {
    }

    private Soon sessionsFromTheNextHalfHour(int sessions) {
        ZonedDateTime now = ZonedDateTime.now(CAMPUS).truncatedTo(ChronoUnit.MINUTES);
        ZonedDateTime first = now.getMinute() < 30 ? now.withMinute(30) : now.plusHours(1).withMinute(0);
        LocalTime farAway = first.plusHours(12).toLocalTime();
        LocalTime keep = farAway.equals(LocalTime.of(23, 30)) ? farAway.minusMinutes(30) : farAway;
        Long ruleId = jdbc.queryForObject("""
                INSERT INTO availability_rules (mentor_id, day_of_week, start_time, end_time, start_date, end_date,
                    slot_minutes, capacity, mode, meeting_link, created_at)
                VALUES (?, ?, '00:00', '23:30', ?, ?, 30, 3, 'ONLINE', 'https://meet.example.com/maya', now())
                RETURNING rule_id""", Long.class, maya.mentorId(), first.getDayOfWeek().name(),
                first.toLocalDate(), first.toLocalDate());
        List<Long> slots = new ArrayList<>();
        for (int i = 0; i < sessions; i++) {
            Instant start = first.plusMinutes(30L * i).toInstant();
            slots.add(jdbc.queryForObject("""
                    INSERT INTO slots (rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    VALUES (?, ?, ?, ?, 3, 'OPEN', 'ONLINE', 'https://meet.example.com/maya')
                    RETURNING slot_id""", Long.class, ruleId, maya.mentorId(), Timestamp.from(start),
                    Timestamp.from(start.plus(Duration.ofMinutes(30)))));
        }
        slots.stream().map(this::campusDayOf).distinct().forEach(day -> {
            Instant start = day.atTime(keep).atZone(CAMPUS).toInstant();
            jdbc.update("""
                    INSERT INTO slots (rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                    VALUES (?, ?, ?, ?, 3, 'OPEN', 'ONLINE', 'https://meet.example.com/maya')""", ruleId,
                    maya.mentorId(), Timestamp.from(start), Timestamp.from(start.plus(Duration.ofMinutes(30))));
        });
        return new Soon(slots, keep.toString(), keep.plusMinutes(30).toString());
    }

    @Test
    void shortening_cancelsTheSessionsOutsideTheNewTimes_onThatDayAndLater_withTheirBookings() throws Exception {
        List<Long> slots = tuesdays(3);
        Session ana = studentWithProfile();
        Session sam = studentWithProfile();
        long anas = createBooking(ana, at(slots, 2, 5));
        long sams = createBooking(sam, at(slots, 2, 0));
        List<Long> removed = List.of(at(slots, 2, 4), at(slots, 2, 5), at(slots, 3, 4), at(slots, 3, 5));

        JsonNode preview = body(preview(maya.session(), at(slots, 2, 2), "LATER", "14:00", "16:00")
                .andExpect(status().isOk()));
        assertEquals(removed, ids(preview.get("cancelledSessionIds")));
        assertEquals(List.of(), ids(preview.get("keptSessionIds")));
        assertEquals(List.of(anas), ids(preview.get("bookingIds")));

        shorten(maya.session(), at(slots, 2, 2), "LATER", "14:00", "16:00", List.of(anas), REASON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(4))
                .andExpect(jsonPath("$.keptSessions").value(0))
                .andExpect(jsonPath("$.cancelledBookings").value(1));

        for (long slotId : slots) {
            assertEquals(removed.contains(slotId) ? "CANCELLED" : "OPEN", slotStatus(slotId), "slot " + slotId);
        }
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledBy").value("MENTOR"))
                .andExpect(jsonPath("$.cancelReason").value(REASON));
        doGet("/api/bookings/" + sams, sam).andExpect(jsonPath("$.status").value("BOOKED"));
        assertEquals(0, jdbc.queryForObject("SELECT booked_count FROM slots WHERE slot_id = ?", Integer.class,
                at(slots, 2, 5)));
    }

    @Test
    void shorteningOneDay_canMoveTheStart_andLeavesOtherDaysAndOtherHoursAlone() throws Exception {
        List<Long> slots = tuesdays(2);
        List<Long> evening = publish(maya, firstDay, "18:00", "19:00", 2);

        shorten(maya.session(), at(slots, 1, 3), "DAY", "15:00", "17:00", List.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(2));

        for (long slotId : slots) {
            boolean removed = slotId == at(slots, 1, 0) || slotId == at(slots, 1, 1);
            assertEquals(removed ? "CANCELLED" : "OPEN", slotStatus(slotId), "slot " + slotId);
        }
        evening.forEach(slotId -> assertEquals("OPEN", slotStatus(slotId)));
    }

    @Test
    void thisDayAndLater_fromALateSession_includesThatDaysEarlierSessions() throws Exception {
        List<Long> slots = tuesdays(2);

        shorten(maya.session(), at(slots, 1, 5), "LATER", "15:00", "17:00", List.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(4));

        for (int week = 1; week <= 2; week++) {
            assertEquals(List.of("CANCELLED", "CANCELLED", "OPEN"),
                    List.of(slotStatus(at(slots, week, 0)), slotStatus(at(slots, week, 1)), slotStatus(at(slots, week, 2))));
        }
    }

    @Test
    void theNewTimes_areCampusClockTimes_whenTheClocksChange() throws Exception {
        List<Long> slots = tuesdays(16);

        shorten(maya.session(), slots.get(0), "LATER", "14:00", "16:00", List.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(32));

        List<Map<String, Object>> open = jdbc.queryForList("SELECT starts_at FROM slots WHERE slot_id IN ("
                + String.join(",", slots.stream().map(String::valueOf).toList()) + ") AND status = 'OPEN'");
        assertEquals(64, open.size());
        for (Map<String, Object> row : open) {
            LocalTime start = ((Timestamp) row.get("starts_at")).toInstant().atZone(CAMPUS).toLocalTime();
            assertTrue(!start.isBefore(LocalTime.of(14, 0)) && start.isBefore(LocalTime.of(16, 0)), "kept " + start);
        }
    }

    @Test
    void theNewTimes_mustBeOnSessionEdges_insideTheHours_andRemoveSomething() throws Exception {
        long slotId = tuesdays(1).get(0);

        for (String[] times : new String[][] {
                {"14:15", "16:00", "Choose times on the session edges of these hours"},
                {"14:30:30", "16:00", "Choose times on the session edges of these hours"},
                {"13:00", "16:00", "Choose times inside these hours (2:00 PM to 5:00 PM)"},
                {"14:00", "17:30", "Choose times inside these hours (2:00 PM to 5:00 PM)"},
                {"16:00", "15:00", "End time must be after start time"},
                {"15:00", "15:00", "End time must be after start time"},
                {"14:00", "17:00", "These times don't remove any sessions"}}) {
            shorten(maya.session(), slotId, "LATER", times[0], times[1], List.of(), null)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(times[2]));
            preview(maya.session(), slotId, "LATER", times[0], times[1]).andExpect(status().isBadRequest());
        }
        shorten(maya.session(), slotId, "SESSION", "14:00", "16:00", List.of(), null)
                .andExpect(status().isBadRequest());
        doPost("/api/availability/slots/" + slotId + "/shorten", maya.session(), Map.of("scope", "DAY"))
                .andExpect(status().isBadRequest());
        assertEquals("OPEN", slotStatus(slotId));
    }

    @Test
    void sessionsThatStartedOrWereCancelled_areNeverChanged() throws Exception {
        List<Long> slots = tuesdays(2);
        startIn(at(slots, 1, 5), Duration.ofMinutes(-10));
        doPost("/api/availability/slots/" + at(slots, 2, 0) + "/cancel", maya.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());

        shorten(maya.session(), at(slots, 1, 0), "LATER", "15:00", "16:00", List.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(6));

        assertEquals("OPEN", slotStatus(at(slots, 1, 5)));
        for (int index : new int[] {0, 1, 4}) {
            assertEquals("CANCELLED", slotStatus(at(slots, 1, index)));
        }
        assertEquals(List.of("OPEN", "OPEN"), List.of(slotStatus(at(slots, 1, 2)), slotStatus(at(slots, 1, 3))));
    }

    @Test
    void sessionsWithinTheHour_areKept_booked_orNot() throws Exception {
        Soon soon = sessionsFromTheNextHalfHour(3);
        long soonEmpty = soon.slots().get(0);
        long soonBooked = soon.slots().get(1);
        long later = soon.slots().get(2);
        Session ana = studentWithProfile();
        long anas = createBooking(ana, soonBooked);

        JsonNode preview = body(preview(maya.session(), soonEmpty, "LATER", soon.from(), soon.to())
                .andExpect(status().isOk()));
        assertEquals(List.of(later), ids(preview.get("cancelledSessionIds")));
        assertEquals(List.of(soonEmpty, soonBooked), ids(preview.get("keptSessionIds")));
        assertEquals(List.of(), ids(preview.get("bookingIds")));

        shorten(maya.session(), soonEmpty, "LATER", soon.from(), soon.to(), List.of(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(1))
                .andExpect(jsonPath("$.keptSessions").value(2))
                .andExpect(jsonPath("$.cancelledBookings").value(0));

        assertEquals(List.of("OPEN", "OPEN", "CANCELLED"),
                List.of(slotStatus(soonEmpty), slotStatus(soonBooked), slotStatus(later)));
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.status").value("BOOKED"));
    }

    @Test
    void whenEverySessionItWouldRemoveIsWithinTheHour_itIsRefused() throws Exception {
        Soon soon = sessionsFromTheNextHalfHour(2);

        for (ResultActions attempt : List.of(
                preview(maya.session(), soon.slots().get(0), "LATER", soon.from(), soon.to()),
                shorten(maya.session(), soon.slots().get(0), "LATER", soon.from(), soon.to(), List.of(), null))) {
            attempt.andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(
                    "Sessions can be cancelled up to 1 hour before they start. Email your students instead"));
        }
        assertEquals("OPEN", slotStatus(soon.slots().get(1)));
    }

    @Test
    void aReason_isNeededOnlyWhenBookingsAreCancelled_andAtMost500Characters() throws Exception {
        List<Long> slots = tuesdays(1);
        long anas = createBooking(studentWithProfile(), at(slots, 1, 5));

        for (String reason : new String[] {null, "  ", "x".repeat(501)}) {
            shorten(maya.session(), at(slots, 1, 0), "DAY", "14:00", "16:00", List.of(anas), reason)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.cancelReason").exists());
        }
        assertEquals("OPEN", slotStatus(at(slots, 1, 5)));

        shorten(maya.session(), at(slots, 1, 0), "DAY", "14:00", "16:00", List.of(anas), "x".repeat(500))
                .andExpect(status().isOk());
    }

    @Test
    void aBookingMadeAfterThePreview_stopsTheSave() throws Exception {
        List<Long> slots = tuesdays(1);
        JsonNode preview = body(preview(maya.session(), at(slots, 1, 0), "DAY", "14:00", "16:00"));
        assertEquals(List.of(), ids(preview.get("bookingIds")));
        createBooking(studentWithProfile(), at(slots, 1, 4));

        shorten(maya.session(), at(slots, 1, 0), "DAY", "14:00", "16:00", List.of(), REASON)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The bookings for these sessions just changed. Check them and save again"));
        assertEquals("OPEN", slotStatus(at(slots, 1, 4)));
    }

    @Test
    void onlyTheSessionsMentor_shortensIt_andOnlyWhileApproved_andNotOnceItStartedOrWasCancelled() throws Exception {
        List<Long> slots = tuesdays(1);
        long slotId = at(slots, 1, 0);
        Mentor other = mentorWithProfile();

        shorten(other.session(), slotId, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isNotFound());
        preview(other.session(), slotId, "DAY", "14:00", "16:00").andExpect(status().isNotFound());
        shorten(maya.session(), Long.MAX_VALUE, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isNotFound());
        shorten(studentWithProfile(), slotId, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isForbidden());

        long started = at(slots, 1, 1);
        startIn(started, Duration.ofMinutes(-5));
        shorten(maya.session(), started, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session has already started"));
        long cancelled = at(slots, 1, 2);
        doPost("/api/availability/slots/" + cancelled + "/cancel", maya.session(), Map.of("reason", "Ill"));
        shorten(maya.session(), cancelled, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));

        setApproval(maya, "REMOVED", "Complaints");
        shorten(maya.session(), slotId, "DAY", "14:00", "16:00", List.of(), null).andExpect(status().isConflict());
        preview(maya.session(), slotId, "DAY", "14:00", "16:00").andExpect(status().isConflict());
        doGet("/api/availability/slots/" + slotId + "/end-hours", maya.session()).andExpect(status().isConflict());
        assertEquals("OPEN", slotStatus(at(slots, 1, 5)));
    }

    @Test
    void shortening_alwaysKeepsASessionOnEachDay_evenAfterAnEarlierShortening() throws Exception {
        List<Long> slots = tuesdays(2);
        shorten(maya.session(), at(slots, 1, 0), "LATER", "14:00", "16:00", List.of(), null).andExpect(status().isOk());

        for (ResultActions attempt : List.of(
                preview(maya.session(), at(slots, 1, 0), "LATER", "16:00", "17:00"),
                shorten(maya.session(), at(slots, 1, 0), "LATER", "16:00", "17:00", List.of(), null))) {
            attempt.andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(
                    "Keep at least one session on each day. To stop these hours, end them instead"));
        }
        assertEquals("OPEN", slotStatus(at(slots, 2, 0)));
    }

    @Test
    void aStudentCanBookAgain_onlyAfterTheirMentorCancelled_aSessionStillAhead_whileTheMentorIsApproved() throws Exception {
        List<Long> slots = tuesdays(1);
        Session ana = studentWithProfile();
        Session sam = studentWithProfile();
        long anas = createBooking(ana, at(slots, 1, 5));
        long sams = createBooking(sam, at(slots, 1, 4));
        doPost("/api/bookings/" + sams + "/cancel", sam, Map.of()).andExpect(status().isOk());
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.canBookAgain").value(false));

        shorten(maya.session(), at(slots, 1, 0), "DAY", "14:00", "16:00", List.of(anas), REASON)
                .andExpect(status().isOk());

        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.canBookAgain").value(true));
        doGet("/api/bookings/" + sams, sam).andExpect(jsonPath("$.canBookAgain").value(false));
        startIn(at(slots, 1, 5), Duration.ofMinutes(-5));
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.canBookAgain").value(false));
        startIn(at(slots, 1, 5), Duration.ofDays(1));
        setApproval(maya, "REMOVED", "Complaints");
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.canBookAgain").value(false));
    }

    @Test
    void endingTheHours_cancelsThisAndEveryLaterSession_withTheReason() throws Exception {
        List<Long> slots = tuesdays(3);
        Session ana = studentWithProfile();
        long anas = createBooking(ana, at(slots, 3, 1));

        JsonNode preview = body(doGet("/api/availability/slots/" + at(slots, 2, 2) + "/end-hours", maya.session())
                .andExpect(status().isOk()));
        assertEquals(List.of(anas), ids(preview.get("bookingIds")));

        endHours(maya.session(), at(slots, 2, 2), List.of(anas), REASON)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(10))
                .andExpect(jsonPath("$.keptSessions").value(0))
                .andExpect(jsonPath("$.cancelledBookings").value(1));

        for (int week = 1; week <= 3; week++) {
            for (int index = 0; index < PER_DAY; index++) {
                boolean removed = week == 3 || (week == 2 && index >= 2);
                assertEquals(removed ? "CANCELLED" : "OPEN", slotStatus(at(slots, week, index)),
                        "week " + week + " slot " + index);
            }
        }
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.cancelReason").value(REASON));
    }

    @Test
    void endingTheHours_alwaysNeedsAReason_andStopsIfTheBookingsChanged() throws Exception {
        List<Long> slots = tuesdays(1);

        for (String reason : new String[] {null, " ", "x".repeat(501)}) {
            endHours(maya.session(), at(slots, 1, 0), List.of(), reason).andExpect(status().isBadRequest());
        }
        long anas = createBooking(studentWithProfile(), at(slots, 1, 3));
        endHours(maya.session(), at(slots, 1, 0), List.of(), REASON).andExpect(status().isConflict());
        endHours(studentWithProfile(), at(slots, 1, 0), List.of(anas), REASON).andExpect(status().isForbidden());
        assertEquals("OPEN", slotStatus(at(slots, 1, 0)));

        endHours(maya.session(), at(slots, 1, 0), List.of(anas), REASON).andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledSessions").value(PER_DAY));
    }
}
