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

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionCoursesApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);
    private static final ZoneId CAMPUS = ZoneId.of("America/Los_Angeles");
    private static final LocalDate FIRST_DAY = LocalDate.now(CAMPUS).plusWeeks(1);

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;
    private Mentor mentor;
    private long subjectId;
    private long math151;
    private long math152;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        mentor = mentorWithProfile();
        subjectId = createSubject(admin, uniqueSubject());
        math151 = approvedCourse(admin, mentor, subjectId, "151");
        math152 = approvedCourse(admin, mentor, subjectId, "152");
    }

    private ResultActions publish(List<Long> courseIds, int capacity, int weeks) throws Exception {
        return publish(FIRST_DAY, courseIds, capacity, weeks);
    }

    private ResultActions publish(LocalDate firstDay, List<Long> courseIds, int capacity, int weeks) throws Exception {
        Map<String, Object> hours = new HashMap<>(Map.of(
                "dayOfWeek", firstDay.getDayOfWeek().name(), "startTime", "15:00", "endTime", "18:00",
                "startDate", firstDay.toString(), "endDate", firstDay.plusWeeks(weeks - 1).toString(),
                "slotMinutes", 60, "capacity", capacity, "mode", "ONLINE",
                "meetingLink", "https://meet.example.com/abc"));
        if (courseIds != null) {
            hours.put("courseIds", courseIds);
        }
        return doPost("/api/availability", mentor.session(), hours);
    }

    private List<Long> publishedSlots(int weeks) throws Exception {
        return publishedSlots(FIRST_DAY, weeks);
    }

    private List<Long> publishedSlots(LocalDate firstDay, int weeks) throws Exception {
        JsonNode slots = body(publish(firstDay, null, 3, weeks).andExpect(status().isCreated())).get("slots");
        return slots.findValues("slotId").stream().map(JsonNode::asLong).toList();
    }

    private ResultActions change(Session as, long slotId, String scope, List<Long> courseIds, List<Long> seen,
                                 String cancelReason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("scope", scope);
        body.put("courseIds", courseIds);
        body.put("seenBookingIds", seen);
        body.put("cancelReason", cancelReason);
        return doPut("/api/availability/slots/" + slotId + "/topics", as, body);
    }

    private ResultActions limitTo(long slotId, Long... courseIds) throws Exception {
        return change(mentor.session(), slotId, "SESSION", List.of(courseIds), List.of(), null);
    }

    private ResultActions uncovered(long slotId, String scope, long courseId) throws Exception {
        return doGet("/api/availability/slots/" + slotId + "/topics/uncovered?scope=" + scope + "&courseIds=" + courseId,
                mentor.session());
    }

    private ResultActions book(long slotId, Long taskId) throws Exception {
        Map<String, Object> booking = new HashMap<>();
        booking.put("slotId", slotId);
        booking.put("taskId", taskId);
        return doPost("/api/bookings", studentWithProfile(), booking);
    }

    private JsonNode slotSeenByMentor(long slotId) throws Exception {
        for (JsonNode slot : body(doGet("/api/availability/slots", mentor.session()))) {
            if (slot.get("slotId").asLong() == slotId) {
                return slot;
            }
        }
        throw new AssertionError("The mentor can't see session " + slotId);
    }

    private void assertTopics(long slotId, boolean coursesOnly, String... numbers) throws Exception {
        JsonNode slot = slotSeenByMentor(slotId);
        assertEquals(coursesOnly, slot.get("coursesOnly").asBoolean());
        assertEquals(List.of(numbers), slot.get("courses").findValuesAsText("number"));
    }

    private ResultActions openTimes() throws Exception {
        return doGet("/api/mentors/" + mentor.mentorId() + "/slots", studentWithProfile());
    }

    private void assertBooking(Session student, long bookingId, String status, String reason) throws Exception {
        doGet("/api/bookings/" + bookingId, student)
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.cancelReason").value(reason));
    }

    private void assertBookedCount(int expected, long slotId) {
        assertEquals(expected, jdbc.queryForObject("SELECT booked_count FROM slots WHERE slot_id = ?", Integer.class,
                slotId));
    }

    @Test
    void publishing_givesEverySessionItsOwnList_andLeavingItOutMeansAnyTopic() throws Exception {
        JsonNode listed = body(publish(List.of(math152, math151), 3, 2).andExpect(status().isCreated())).get("slots");

        assertEquals(6, listed.size());
        for (JsonNode slot : listed) {
            assertTopics(slot.get("slotId").asLong(), true, "151", "152");
        }
        long open = createSlot(mentor, Duration.ofDays(40), "ONLINE", 3);
        assertTopics(open, false);
        book(open, null).andExpect(status().isCreated());
    }

    @Test
    void publishing_refusesCoursesThatCannotBeListed_andSavesNothing() throws Exception {
        long waiting = askForCourse(mentor, subjectId, "200");
        long someoneElses = approvedCourse(admin, mentorWithProfile(), subjectId, "151");
        long dropped = approvedCourse(admin, mentor, subjectId, "300");
        doPost("/api/mentors/courses/" + dropped + "/drop", mentor.session(), Map.of()).andExpect(status().isOk());

        publish(List.of(math151), 1, 1).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only group sessions can list courses"));
        publish(List.of(), 3, 1).andExpect(status().isBadRequest());
        for (long courseId : new long[]{waiting, someoneElses, dropped, 999999}) {
            publish(List.of(math151, courseId), 3, 1).andExpect(status().isConflict());
        }

        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM slots WHERE mentor_id = ?", Integer.class,
                mentor.mentorId()));
    }

    @Test
    void aListedSession_takesOnlyItsCourses_andARefusalTakesNoSeat() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        limitTo(slotId, math151).andExpect(status().isOk());

        for (Long taskId : new Long[]{null, tutoringTask(math152), createTask(mentor.session())}) {
            book(slotId, taskId).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("This session doesn't cover that. Choose another time or topic"));
        }
        assertBookedCount(0, slotId);

        openTimes().andExpect(jsonPath("$[0].coursesOnly").value(true))
                .andExpect(jsonPath("$[0].courses.length()").value(1))
                .andExpect(jsonPath("$[0].courses[0].courseId").value(math151));
        book(slotId, tutoringTask(math151)).andExpect(status().isCreated());
        assertBookedCount(1, slotId);
    }

    @ParameterizedTest
    @CsvSource({"SESSION, 4", "DAY, 3 4 5", "LATER, 4 5 6 7 8"})
    void aChange_reachesOnlyTheSessionsChosen_acrossAClockChange(String scope, String changed) throws Exception {
        ZonedDateTime clockChange = CAMPUS.getRules()
                .nextTransition(Instant.now().plus(Duration.ofDays(14))).getInstant().atZone(CAMPUS);
        List<Long> slots = publishedSlots(clockChange.toLocalDate().minusWeeks(1), 3);
        long otherHours = createSlot(mentor, clockChange.plusDays(2).toInstant(), "ONLINE", 3);
        List<String> expected = List.of(changed.split(" "));

        change(mentor.session(), slots.get(4), scope, List.of(math151), List.of(), null).andExpect(status().isOk())
                .andExpect(jsonPath("$.changedSessions").value(expected.size()));

        List<String> limited = new ArrayList<>();
        for (int i = 0; i < slots.size(); i++) {
            if (slotSeenByMentor(slots.get(i)).get("coursesOnly").asBoolean()) {
                limited.add(String.valueOf(i));
            }
        }
        assertEquals(expected, limited);
        assertTopics(otherHours, false);
    }

    @Test
    void startedAndCancelledSessions_areNeverChanged() throws Exception {
        List<Long> slots = publishedSlots(2);
        long started = slots.get(0);
        long cancelled = slots.get(4);
        jdbc.update("UPDATE slots SET starts_at = now() - interval '5 minutes', ends_at = now() + interval '55 minutes' "
                + "WHERE slot_id = ?", started);
        doPost("/api/availability/slots/" + cancelled + "/cancel", mentor.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());

        limitTo(started, math151).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session has already started"));
        limitTo(cancelled, math151).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));
        change(mentor.session(), slots.get(1), "LATER", List.of(math151), List.of(), null)
                .andExpect(jsonPath("$.changedSessions").value(4));

        assertTopics(started, false);
        assertTopics(cancelled, false);
    }

    @Test
    void changingAWholeDay_skipsASessionThatAlreadyStarted() throws Exception {
        List<Long> slots = publishedSlots(1);
        ZonedDateTime midnight = LocalDate.now(CAMPUS).atStartOfDay(CAMPUS);
        startAt(slots.get(0), midnight);
        startAt(slots.get(1), midnight.plusDays(1).minusSeconds(30));

        change(mentor.session(), slots.get(1), "DAY", List.of(math151), List.of(), null)
                .andExpect(jsonPath("$.changedSessions").value(1));

        assertEquals(List.of(false, true), jdbc.queryForList("SELECT courses_only FROM slots WHERE slot_id IN (?, ?) "
                + "ORDER BY slot_id", Boolean.class, slots.get(0), slots.get(1)));
    }

    private void startAt(long slotId, ZonedDateTime start) {
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?", Timestamp.from(start.toInstant()),
                Timestamp.from(start.plusSeconds(10).toInstant()), slotId);
    }

    @Test
    void onlyTheSessionsMentor_canChangeIt_andOnlyToCoursesTheyMayList() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        long oneOnOne = createSlot(mentor, Duration.ofDays(8), "ONLINE", 1);
        long waiting = askForCourse(mentor, subjectId, "200");
        Mentor other = mentorWithProfile();
        long theirs = approvedCourse(admin, other, subjectId, "151");
        List<Long> only151 = List.of(math151);

        change(null, slotId, "SESSION", only151, List.of(), null).andExpect(status().isUnauthorized());
        change(studentWithProfile(), slotId, "SESSION", only151, List.of(), null).andExpect(status().isForbidden());
        change(other.session(), slotId, "SESSION", List.of(theirs), List.of(), null).andExpect(status().isNotFound());
        doGet("/api/availability/slots/" + slotId + "/topics/uncovered?scope=SESSION", other.session())
                .andExpect(status().isNotFound());
        limitTo(oneOnOne, math151).andExpect(status().isBadRequest());
        limitTo(slotId).andExpect(status().isBadRequest());
        limitTo(slotId, math151, waiting).andExpect(status().isConflict());
        limitTo(slotId, theirs).andExpect(status().isConflict());
        uncovered(slotId, "SESSION", theirs).andExpect(status().isConflict());
        assertTopics(slotId, false);

        int status = duringAnUncommitted("approval_status = 'REMOVED', refusal_reason = 'Complaints'", mentor,
                () -> limitTo(slotId, math151)).get();
        assertEquals(409, status);
        assertTopics(slotId, false);
    }

    @Test
    void bookingsTheNewListDoesNotCover_areKept_untilTheMentorCancelsThem() throws Exception {
        List<Long> slots = publishedSlots(2);
        long firstSlot = slots.get(0);
        long laterSlot = slots.get(3);
        Session leo = studentWithProfile();
        Session ana = studentWithProfile();
        Session kim = studentWithProfile();
        long leos = createBooking(leo, firstSlot, tutoringTask(math152));
        long anas = createBooking(ana, firstSlot, tutoringTask(math151));
        long kims = createBooking(kim, laterSlot);
        long elsewhere = createBooking(leo, createSlot(mentor, Duration.ofDays(60), "ONLINE", 3), tutoringTask(math152));

        uncovered(firstSlot, "LATER", math151).andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingIds.length()").value(2))
                .andExpect(jsonPath("$.bookingIds[0]").value(leos))
                .andExpect(jsonPath("$.bookingIds[1]").value(kims))
                .andExpect(jsonPath("$.tooSoonToCancel").value(0));
        change(mentor.session(), firstSlot, "LATER", List.of(math151), List.of(leos, kims), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings").value(0))
                .andExpect(jsonPath("$.keptBookings").value(2));
        assertBooking(leo, leos, "BOOKED", null);
        assertBooking(kim, kims, "BOOKED", null);
        book(firstSlot, tutoringTask(math152)).andExpect(status().isConflict());

        change(mentor.session(), firstSlot, "LATER", List.of(math151), List.of(kims, leos), "Midterm week")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBookings").value(2))
                .andExpect(jsonPath("$.keptBookings").value(0));

        assertBooking(leo, leos, "CANCELLED", "Midterm week");
        assertBooking(kim, kims, "CANCELLED", "Midterm week");
        assertBooking(ana, anas, "BOOKED", null);
        assertBooking(leo, elsewhere, "BOOKED", null);
        assertBookedCount(1, firstSlot);
        assertBookedCount(0, laterSlot);
        doGet("/api/bookings/" + leos, leo).andExpect(jsonPath("$.cancelledBy").value("MENTOR"));
    }

    @Test
    void bookingsWithinTheHour_areKept_evenWhenCancelling() throws Exception {
        long soon = createSlot(mentor, Duration.ofMinutes(59), "ONLINE", 3);
        Session student = studentWithProfile();
        long bookingId = createBooking(student, soon, tutoringTask(math152));

        uncovered(soon, "SESSION", math151).andExpect(jsonPath("$.tooSoonToCancel").value(1));
        change(mentor.session(), soon, "SESSION", List.of(math151), List.of(bookingId), "Midterm week")
                .andExpect(jsonPath("$.cancelledBookings").value(0))
                .andExpect(jsonPath("$.keptBookings").value(1));

        assertBooking(student, bookingId, "BOOKED", null);
        assertBookedCount(1, soon);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 501})
    void cancellingBookings_needsAReasonOfAtMost500Characters(int length) throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);

        change(mentor.session(), slotId, "SESSION", List.of(math151), List.of(), "x".repeat(length))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.cancelReason").exists());

        assertTopics(slotId, false);
    }

    @Test
    void bookingsThatChangedSinceTheMentorLooked_stopTheChange() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        Session leo = studentWithProfile();
        long leos = createBooking(leo, slotId, tutoringTask(math152));

        change(mentor.session(), slotId, "SESSION", List.of(math151), List.of(), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("The bookings for this session just changed. Check them and save again"));
        long kims = createBooking(studentWithProfile(), slotId);
        change(mentor.session(), slotId, "SESSION", List.of(math151), List.of(leos), "Midterm week")
                .andExpect(status().isConflict());
        assertBooking(leo, leos, "BOOKED", null);
        assertTopics(slotId, false);

        doPost("/api/bookings/" + leos + "/cancel", leo, Map.of()).andExpect(status().isOk());
        change(mentor.session(), slotId, "SESSION", List.of(math151), List.of(leos, kims), null)
                .andExpect(status().isConflict());
        change(mentor.session(), slotId, "SESSION", List.of(math151), List.of(kims), null).andExpect(status().isOk());
    }

    @Test
    void losingItsLastCourse_pausesASession_untilTheCourseReturnsOrTheMentorOpensIt() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        Session student = studentWithProfile();
        long kept = createBooking(student, slotId);
        change(mentor.session(), slotId, "SESSION", List.of(math151, math152), List.of(kept), null)
                .andExpect(status().isOk());

        doPost("/api/admin/courses/" + math152 + "/withdraw", admin, Map.of("reason", "Complaints"))
                .andExpect(status().isOk());
        assertTopics(slotId, true, "151");
        openTimes().andExpect(jsonPath("$[0].courses.length()").value(1));
        doPost("/api/mentors/courses/" + math151 + "/drop", mentor.session(), Map.of()).andExpect(status().isOk());

        assertTopics(slotId, true);
        openTimes().andExpect(jsonPath("$").isEmpty());
        book(slotId, null).andExpect(status().isConflict());
        book(slotId, createTask(mentor.session())).andExpect(status().isConflict());
        assertBooking(student, kept, "BOOKED", null);

        approvedCourse(admin, mentor, subjectId, "151");
        assertTopics(slotId, true, "151");
        book(slotId, tutoringTask(math151)).andExpect(status().isCreated());

        change(mentor.session(), slotId, "SESSION", null, List.of(), null).andExpect(status().isOk());
        assertTopics(slotId, false);
        book(slotId, null).andExpect(status().isCreated());
    }

    @Test
    void aCourseApprovedAgain_staysOffAListTheMentorChangedMeanwhile() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        limitTo(slotId, math151).andExpect(status().isOk());
        doPost("/api/mentors/courses/" + math151 + "/drop", mentor.session(), Map.of()).andExpect(status().isOk());
        limitTo(slotId, math152).andExpect(status().isOk());

        approvedCourse(admin, mentor, subjectId, "151");

        assertTopics(slotId, true, "152");
    }
}
