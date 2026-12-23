package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MoveSessionsApiTest extends IntegrationTest {

    private static final int PER_DAY = 6;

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

    private List<Long> afternoons(int weeks) throws Exception {
        return publish(maya, firstDay, "14:00", "17:00", weeks);
    }

    private static long at(List<Long> slots, int week, int index) {
        return slots.get((week - 1) * PER_DAY + index);
    }

    private ResultActions move(Session as, long slotId, Map<String, Object> where, List<Long> seenBookingIds)
            throws Exception {
        Map<String, Object> request = new HashMap<>(where);
        request.put("seenBookingIds", seenBookingIds);
        return doPost("/api/availability/slots/" + slotId + "/move", as, request);
    }

    private static Map<String, Object> toDate(String scope, LocalDate date, String startTime) {
        return Map.of("scope", scope, "date", date.toString(), "startTime", startTime);
    }

    private LocalDateTime startsAt(long slotId) {
        return jdbc.queryForObject("SELECT starts_at FROM slots WHERE slot_id = ?", Timestamp.class, slotId)
                .toInstant().atZone(CAMPUS).toLocalDateTime();
    }

    private static Map<String, Object> toWeekday(String day, String startTime) {
        return Map.of("scope", "LATER", "dayOfWeek", day, "startTime", startTime);
    }

    private ResultActions preview(Session as, long slotId, String query) throws Exception {
        return doGet("/api/availability/slots/" + slotId + "/move?" + query, as);
    }

    private static List<Long> ids(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).map(JsonNode::asLong).toList();
    }

    private String slotStatus(long slotId) {
        return jdbc.queryForObject("SELECT status FROM slots WHERE slot_id = ?", String.class, slotId);
    }

    private Map<String, Object> ruleOf(long slotId) {
        return jdbc.queryForMap("SELECT r.* FROM availability_rules r JOIN slots s ON s.rule_id = r.rule_id "
                + "WHERE s.slot_id = ?", slotId);
    }

    private long soonSession(Duration untilStart) {
        Instant start = Instant.now().plus(untilStart).truncatedTo(ChronoUnit.MINUTES);
        Long ruleId = jdbc.queryForObject("""
                INSERT INTO availability_rules (mentor_id, day_of_week, start_time, end_time, start_date, end_date,
                    slot_minutes, capacity, mode, meeting_link, created_at)
                VALUES (?, 'MONDAY', '00:00', '23:30', ?, ?, 30, 3, 'ONLINE', 'https://meet.example.com/maya', now())
                RETURNING rule_id""", Long.class, maya.mentorId(), LocalDate.now(CAMPUS), LocalDate.now(CAMPUS));
        return jdbc.queryForObject("""
                INSERT INTO slots (rule_id, mentor_id, starts_at, ends_at, capacity, status, mode, meeting_link)
                VALUES (?, ?, ?, ?, 3, 'OPEN', 'ONLINE', 'https://meet.example.com/maya') RETURNING slot_id""",
                Long.class, ruleId, maya.mentorId(), Timestamp.from(start), Timestamp.from(start.plus(Duration.ofMinutes(30))));
    }

    @Test
    void oneSessionMovesToANewDateAndTime_withItsBookingAndSeats() throws Exception {
        List<Long> slots = afternoons(2);
        long chosen = at(slots, 1, 0);
        Session ana = studentWithProfile();
        long anas = createBooking(ana, chosen);
        LocalDate thursday = firstDay.plusDays(2);

        move(maya.session(), chosen, toDate("SESSION", thursday, "10:00"), List.of(anas))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movedSessions").value(1))
                .andExpect(jsonPath("$.keptSessions").value(0))
                .andExpect(jsonPath("$.movedBookings").value(1));

        assertEquals(thursday.atTime(10, 0), startsAt(chosen));
        assertEquals(firstDay.atTime(14, 30), startsAt(at(slots, 1, 1)));
        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.startsAt").value(org.hamcrest.Matchers.startsWith(thursday + "T10:00:00")))
                .andExpect(jsonPath("$.endsAt").value(org.hamcrest.Matchers.startsWith(thursday + "T10:30:00")));
        doGet("/api/availability/slots", maya.session())
                .andExpect(jsonPath("$[?(@.slotId == " + chosen + ")].bookedCount").value(1))
                .andExpect(jsonPath("$[?(@.slotId == " + chosen + ")].weeklyHours.from").value("10:00"))
                .andExpect(jsonPath("$[?(@.slotId == " + chosen + ")].weeklyHours.to").value("10:30"));
    }

    @Test
    void aWholeDayMovesToANewDate_keepingItsTimesApart_andLeavesOtherDaysAlone() throws Exception {
        List<Long> slots = afternoons(2);
        LocalDate friday = firstDay.plusDays(3);

        move(maya.session(), at(slots, 1, 2), toDate("DAY", friday, "16:00"), List.of())
                .andExpect(status().isOk()).andExpect(jsonPath("$.movedSessions").value(PER_DAY));

        for (int index = 0; index < PER_DAY; index++) {
            assertEquals(friday.atTime(15, 0).plusMinutes(30L * index), startsAt(at(slots, 1, index)));
            assertEquals(firstDay.plusWeeks(1).atTime(14, 0).plusMinutes(30L * index), startsAt(at(slots, 2, index)));
        }
        Map<String, Object> moved = ruleOf(at(slots, 1, 0));
        assertEquals("15:00:00", moved.get("start_time").toString());
        assertEquals("18:00:00", moved.get("end_time").toString());
        assertEquals(friday.getDayOfWeek().name(), moved.get("day_of_week"));
        assertEquals(firstDay.plusWeeks(1).toString(), ruleOf(at(slots, 2, 0)).get("end_date").toString());
    }

    @Test
    void thisDayAndLater_movesEachWeekToTheNewWeekday_andTheOldHoursEndTheDayBefore() throws Exception {
        List<Long> slots = afternoons(3);
        String target = firstDay.plusDays(2).getDayOfWeek().name();

        JsonNode preview = body(preview(maya.session(), at(slots, 2, 3), "scope=LATER&dayOfWeek=" + target
                + "&startTime=16:30").andExpect(status().isOk()));
        assertEquals(slots.subList(PER_DAY, 3 * PER_DAY), ids(preview.get("movedSessionIds")));

        move(maya.session(), at(slots, 2, 3), toWeekday(target, "16:30"), List.of())
                .andExpect(status().isOk()).andExpect(jsonPath("$.movedSessions").value(2 * PER_DAY));

        for (int week = 2; week <= 3; week++) {
            LocalDate newDay = firstDay.plusWeeks(week - 1).with(ChronoField.DAY_OF_WEEK, firstDay.plusDays(2).getDayOfWeek().getValue());
            for (int index = 0; index < PER_DAY; index++) {
                assertEquals(newDay.atTime(15, 0).plusMinutes(30L * index), startsAt(at(slots, week, index)));
            }
        }
        assertEquals(firstDay.atTime(14, 0), startsAt(at(slots, 1, 0)));
        assertEquals(firstDay.plusWeeks(1).minusDays(1).toString(), ruleOf(at(slots, 1, 0)).get("end_date").toString());
        assertEquals(ruleOf(at(slots, 2, 0)).get("rule_id"), ruleOf(at(slots, 3, 5)).get("rule_id"));
    }

    @Test
    void backToBackSessions_canShiftLaterTogether() throws Exception {
        List<Long> slots = afternoons(1);

        move(maya.session(), at(slots, 1, 0), toDate("DAY", firstDay, "14:30"), List.of())
                .andExpect(status().isOk()).andExpect(jsonPath("$.movedSessions").value(PER_DAY));

        assertEquals(firstDay.atTime(17, 0), startsAt(at(slots, 1, 5)));
    }

    @Test
    void theNewTimes_areCampusClockTimes_whenTheClocksChange() throws Exception {
        List<Long> slots = afternoons(16);
        String target = firstDay.plusDays(1).getDayOfWeek().name();

        move(maya.session(), slots.get(0), toWeekday(target, "10:00"), List.of()).andExpect(status().isOk());

        for (int week = 1; week <= 16; week++) {
            for (int index = 0; index < PER_DAY; index++) {
                LocalDateTime start = startsAt(at(slots, week, index));
                assertEquals(target, start.getDayOfWeek().name());
                assertEquals(LocalTime.of(10, 0).plusMinutes(30L * index), start.toLocalTime(), "week " + week);
            }
        }
    }

    @Test
    void sessionsWithinTheHour_stayWhereTheyAre_andIfNoneCanMove_itIsRefused() throws Exception {
        long soon = soonSession(Duration.ofMinutes(40));
        String notice = "Sessions can be moved up to 1 hour before they start, to a time at least that far away";

        for (ResultActions attempt : List.of(
                preview(maya.session(), soon, "scope=SESSION&date=" + firstDay + "&startTime=10:00"),
                move(maya.session(), soon, toDate("SESSION", firstDay, "10:00"), List.of()))) {
            attempt.andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(notice));
        }
        Mentor sam = mentorWithProfile();
        long later = publish(sam, firstDay, "14:00", "14:30", 1).get(0);
        LocalDateTime target = LocalDateTime.now(CAMPUS).plusMinutes(20).truncatedTo(ChronoUnit.MINUTES);
        if (target.toLocalTime().isAfter(LocalTime.of(23, 30))) {
            target = target.toLocalDate().plusDays(1).atStartOfDay();
        }
        move(sam.session(), later, toDate("SESSION", target.toLocalDate(), target.toLocalTime().toString()), List.of())
                .andExpect(status().isConflict()).andExpect(jsonPath("$.detail").value(notice));
    }

    @Test
    void theNewTimes_mustStayInOneDay_beInTheFuture_andSayWhere() throws Exception {
        List<Long> slots = afternoons(1);

        for (String start : new String[] {"21:30", "21:00"}) {
            move(maya.session(), at(slots, 1, 0), toDate("DAY", firstDay, start), List.of())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("These times would run past midnight. Choose another start time"));
        }
        move(maya.session(), at(slots, 1, 0), toDate("SESSION", LocalDate.now(CAMPUS).minusDays(1), "10:00"), List.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Choose a time in the future"));
        move(maya.session(), at(slots, 1, 0), Map.of("scope", "SESSION", "startTime", "10:00"), List.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Choose a date"));
        move(maya.session(), at(slots, 1, 0), Map.of("scope", "LATER", "startTime", "10:00"), List.of())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value("Choose a day of the week"));
        assertEquals(firstDay.atTime(14, 0), startsAt(at(slots, 1, 0)));
    }

    @Test
    void movingOntoTheMentorsOtherSessions_isRefused_andSavesNothing() throws Exception {
        List<Long> slots = afternoons(1);
        LocalDate thursday = firstDay.plusDays(2);
        publish(maya, thursday, "10:00", "11:00", 1);

        for (ResultActions attempt : List.of(
                preview(maya.session(), at(slots, 1, 0), "scope=DAY&date=" + thursday + "&startTime=09:30"),
                move(maya.session(), at(slots, 1, 0), toDate("DAY", thursday, "09:30"), List.of()))) {
            attempt.andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("These times overlap slots you already published"));
        }

        assertEquals(firstDay.atTime(14, 0), startsAt(at(slots, 1, 0)));
    }

    @Test
    void movingOntoATimeTheMentorBookedAsAStudent_isRefused() throws Exception {
        Mentor leo = approvedStudentTutor();
        List<Long> leos = publish(leo, firstDay, "14:00", "15:00", 1);
        LocalDate thursday = firstDay.plusDays(2);
        long booked = publish(mentorWithProfile(), thursday, "10:00", "10:30", 1).get(0);
        createBooking(leo.session(), booked);

        for (ResultActions attempt : List.of(
                preview(leo.session(), leos.get(0), "scope=SESSION&date=" + thursday + "&startTime=10:00"),
                move(leo.session(), leos.get(0), toDate("SESSION", thursday, "10:00"), List.of()))) {
            attempt.andExpect(status().isConflict()).andExpect(
                    jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("You booked a session at that time (")));
        }
        assertEquals(firstDay.atTime(14, 0), startsAt(leos.get(0)));
    }

    @Test
    void aBookingMadeAfterThePreview_stopsTheMove() throws Exception {
        List<Long> slots = afternoons(1);
        LocalDate thursday = firstDay.plusDays(2);
        JsonNode preview = body(preview(maya.session(), at(slots, 1, 0), "scope=DAY&date=" + thursday + "&startTime=10:00"));
        assertEquals(List.of(), ids(preview.get("bookingIds")));
        createBooking(studentWithProfile(), at(slots, 1, 3));

        move(maya.session(), at(slots, 1, 0), toDate("DAY", thursday, "10:00"), List.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The bookings for these sessions just changed. Check them and save again"));
        assertEquals(firstDay.atTime(14, 0), startsAt(at(slots, 1, 0)));
    }

    @Test
    void onlyTheSessionsApprovedMentor_movesIt_andNotOnceItStartedOrWasCancelled() throws Exception {
        List<Long> slots = afternoons(1);
        Map<String, Object> where = toDate("SESSION", firstDay.plusDays(2), "10:00");

        move(mentorWithProfile().session(), at(slots, 1, 0), where, List.of()).andExpect(status().isNotFound());
        move(maya.session(), Long.MAX_VALUE, where, List.of()).andExpect(status().isNotFound());
        move(studentWithProfile(), at(slots, 1, 0), where, List.of()).andExpect(status().isForbidden());
        doPost("/api/availability/slots/" + at(slots, 1, 1) + "/cancel", maya.session(), Map.of("reason", "Ill"));
        move(maya.session(), at(slots, 1, 1), where, List.of()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));

        setApproval(maya, "REMOVED", "Complaints");
        move(maya.session(), at(slots, 1, 0), where, List.of()).andExpect(status().isConflict());
        preview(maya.session(), at(slots, 1, 0), "scope=SESSION&date=" + firstDay.plusDays(2) + "&startTime=10:00")
                .andExpect(status().isConflict());
        assertEquals("OPEN", slotStatus(at(slots, 1, 0)));
    }

    @Test
    void aStudentWhoBookedBeforeTheMove_seesIt_andCanCancelUntilTheStart_butLaterBookersFollowTheNotice() throws Exception {
        long session = createSlot(maya, Duration.ofDays(7), "IN_PERSON", 3);
        Session ana = studentWithProfile();
        long anas = createBooking(ana, session);

        move(maya.session(), session, toDate("SESSION", firstDay.plusDays(2), "10:00"), List.of(anas))
                .andExpect(status().isOk());
        Session sam = studentWithProfile();
        long sams = createBooking(sam, session);

        doGet("/api/bookings/" + anas, ana).andExpect(jsonPath("$.movedAt").isNotEmpty())
                .andExpect(jsonPath("$.cancelUntil").value(org.hamcrest.Matchers.startsWith(firstDay.plusDays(2) + "T10:00:00")));
        doGet("/api/bookings/" + sams, sam).andExpect(jsonPath("$.movedAt").isEmpty())
                .andExpect(jsonPath("$.cancelUntil").value(org.hamcrest.Matchers.startsWith(firstDay.plusDays(2) + "T08:00:00")));
        doGet("/api/bookings/mentor", maya.session()).andExpect(jsonPath("$[*].movedAt").value(
                org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.nullValue())));

        Instant soon = Instant.now().plus(Duration.ofMinutes(90));
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?", Timestamp.from(soon),
                Timestamp.from(soon.plus(Duration.ofMinutes(30))), session);
        doPost("/api/bookings/" + sams + "/cancel", sam, Map.of()).andExpect(status().isConflict());
        doPost("/api/bookings/" + anas + "/cancel", ana, Map.of()).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void aBookingThatNowOverlapsAnother_listsIt_onBothBookings_butNotACancelledOne() throws Exception {
        List<Long> slots = afternoons(1);
        LocalDate thursday = firstDay.plusDays(2);
        long leos = publish(mentorWithProfile(), thursday, "10:00", "10:30", 1).get(0);
        long kais = publish(mentorWithProfile(), thursday, "10:00", "10:30", 1).get(0);
        Session ana = studentWithProfile();
        long cancelled = createBooking(ana, kais);
        doPost("/api/bookings/" + cancelled + "/cancel", ana, Map.of()).andExpect(status().isOk());
        long withMaya = createBooking(ana, at(slots, 1, 0));
        long withLeo = createBooking(ana, leos);

        move(maya.session(), at(slots, 1, 0), toDate("SESSION", thursday, "10:00"), List.of(withMaya))
                .andExpect(status().isOk());

        Map<Long, List<Long>> overlaps = new HashMap<>();
        for (JsonNode booking : body(doGet("/api/bookings/student", ana))) {
            overlaps.put(booking.get("bookingId").asLong(), ids(booking.get("overlapsBookingIds")));
        }
        assertEquals(Map.of(withMaya, List.of(withLeo), withLeo, List.of(withMaya), cancelled, List.of()), overlaps);
    }

    @Test
    void aBookingBeingSavedWhenTheMoveStarts_isSeen_andStopsTheMove() throws Exception {
        List<Long> slots = afternoons(1);
        Session ana = studentWithProfile();
        long anasId = jdbc.queryForObject("SELECT student_id FROM students WHERE user_id = ?", Long.class, ana.userId());

        MockHttpServletResponse moved = duringUncommitted(
                () -> move(maya.session(), at(slots, 1, 0), toDate("DAY", firstDay.plusDays(2), "10:00"), List.of()),
                new Sql("UPDATE slots SET booked_count = booked_count + 1 WHERE slot_id = ?", at(slots, 1, 2)),
                new Sql("INSERT INTO bookings (student_id, slot_id, status, created_at) VALUES (?, ?, 'BOOKED', now())",
                        anasId, at(slots, 1, 2))).get();

        assertEquals(409, moved.getStatus());
        assertEquals(firstDay.atTime(14, 0), startsAt(at(slots, 1, 0)));
    }

    @Test
    void thisDayAndLater_ontoAWeekdayAlreadyPastThisWeek_saysToStartFromALaterWeek() throws Exception {
        LocalDate today = LocalDate.now(CAMPUS);
        List<Long> slots = publish(maya, today.plusDays(1), "14:00", "15:00", 2);
        String yesterday = today.minusDays(1).getDayOfWeek().name();
        boolean sameWeek = today.minusDays(1).getDayOfWeek().getValue() < today.plusDays(1).getDayOfWeek().getValue();
        assumeTrue(sameWeek, "yesterday and tomorrow fall in different weeks today");

        move(maya.session(), slots.get(0), toWeekday(yesterday, "10:00"), List.of())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(
                        "That day has already passed this week. Move from a later week's session instead"));
    }

    @Test
    void sessionsAlreadyUnderWay_areNotListedAsClashes() throws Exception {
        List<Long> slots = afternoons(1);
        LocalDate thursday = firstDay.plusDays(2);
        long leos = publish(mentorWithProfile(), thursday, "10:00", "10:30", 1).get(0);
        Session ana = studentWithProfile();
        long withMaya = createBooking(ana, at(slots, 1, 0));
        createBooking(ana, leos);
        move(maya.session(), at(slots, 1, 0), toDate("SESSION", thursday, "10:00"), List.of(withMaya))
                .andExpect(status().isOk());

        Instant started = Instant.now().minus(Duration.ofMinutes(5));
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id IN (?, ?)", Timestamp.from(started),
                Timestamp.from(started.plus(Duration.ofMinutes(30))), at(slots, 1, 0), leos);

        doGet("/api/bookings/student", ana).andExpect(jsonPath("$[*].overlapsBookingIds[*]").isEmpty());
    }
}
