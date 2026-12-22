package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

abstract class HoursTest extends IntegrationTest {

    @Autowired
    protected JdbcTemplate jdbc;

    protected Session admin;
    protected Mentor maya;
    protected long math151;
    protected long math151Task;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        maya = mentorWithProfile();
        math151 = approvedCourse(admin, maya, createSubject(admin, uniqueSubject()), "151");
        math151Task = tutoringTask(math151);
    }

    protected long bookedSession(Mentor mentor, long taskId, Session... students) throws Exception {
        long slotId = laterSession(mentor);
        for (Session student : students) {
            createBooking(student, slotId, taskId);
        }
        return slotId;
    }

    private int sessionsMade;

    protected long laterSession(Mentor mentor) {
        return createSlot(mentor, Duration.ofDays(2).plusHours(++sessionsMade), "ONLINE", 3);
    }

    protected void endedAgo(long slotId, Duration ago) {
        Instant end = Instant.now().minus(ago);
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(end.minus(Duration.ofMinutes(30))), Timestamp.from(end), slotId);
    }

    private int sessionsEnded;

    protected void endedRecently(long slotId) {
        endedAgo(slotId, Duration.ofHours(++sessionsEnded));
    }

    protected long bookingOf(Session student, long slotId) {
        return jdbc.queryForObject("SELECT b.booking_id FROM bookings b JOIN students s ON s.student_id = b.student_id "
                + "WHERE s.user_id = ? AND b.slot_id = ?", Long.class, student.userId(), slotId);
    }

    protected ResultActions logHours(Mentor mentor, long slotId, int minutes, List<Long> present) throws Exception {
        return doPost("/api/availability/slots/" + slotId + "/hours", mentor.session(),
                Map.of("minutes", minutes, "presentBookingIds", present));
    }

    protected long createBookingIdOf(long slotId) {
        return jdbc.queryForObject("SELECT booking_id FROM bookings WHERE slot_id = ?", Long.class, slotId);
    }

    protected long dropInWithCheckIns(Session... students) throws Exception {
        JsonNode slot = publishDropIns(maya, math151, LocalDate.now(CAMPUS).plusWeeks(3), "09:00", "09:30").get(0);
        long slotId = slot.get("slotId").asLong();
        Instant start = Instant.now().plus(Duration.ofMinutes(10));
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?", Timestamp.from(start),
                Timestamp.from(start.plus(Duration.ofMinutes(30))), slotId);
        for (Session student : students) {
            doPost("/api/check-ins", student, Map.of("code", slot.get("checkInCode").asText())).andExpect(status().isOk());
        }
        endedRecently(slotId);
        return slotId;
    }

    protected ResultActions logDropIn(long slotId, int minutes, int walkIns) throws Exception {
        return doPost("/api/availability/slots/" + slotId + "/hours", maya.session(),
                Map.of("minutes", minutes, "presentBookingIds", List.of(), "walkIns", walkIns));
    }

    protected ResultActions changeLog(Mentor mentor, long slotId, int minutes, List<Long> present, int walkIns) throws Exception {
        return doPut("/api/availability/slots/" + slotId + "/hours", mentor.session(),
                Map.of("minutes", minutes, "presentBookingIds", present, "walkIns", walkIns));
    }

    protected static List<String> kinds(JsonNode log) {
        return log.get("changes").findValuesAsText("kind");
    }

    protected long logged(Mentor mentor, long taskId, int minutes, Session... present) throws Exception {
        long slotId = bookedSession(mentor, taskId, present);
        endedRecently(slotId);
        List<Long> bookings = new ArrayList<>();
        for (Session student : present) {
            bookings.add(bookingOf(student, slotId));
        }
        logHours(mentor, slotId, minutes, bookings).andExpect(status().isCreated());
        return slotId;
    }
}
