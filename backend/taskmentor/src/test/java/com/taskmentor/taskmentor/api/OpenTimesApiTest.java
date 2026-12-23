package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpenTimesApiTest extends IntegrationTest {

    private static final Instant NEXT_WEEK = Instant.now().plus(Duration.ofDays(7));

    private Mentor mentor;
    private Session student;

    @BeforeEach
    void fixtures() throws Exception {
        mentor = mentorWithProfile();
        student = studentWithProfile();
    }

    private static Instant minutesLater(int minutes) {
        return NEXT_WEEK.plus(Duration.ofMinutes(minutes));
    }

    private List<Long> openTimes(Session as) throws Exception {
        JsonNode slots = body(doGet("/api/mentors/" + mentor.mentorId() + "/slots", as).andExpect(status().isOk()));
        return slots.findValues("slotId").stream().map(JsonNode::asLong).toList();
    }

    private ResultActions book(Session as, long slotId) throws Exception {
        return doPost("/api/bookings", as, Map.of("slotId", slotId));
    }

    @Test
    void timesOverlappingTheStudentsBooking_areHiddenFromThemOnly_untilTheyCancel() throws Exception {
        long before = createSlot(mentor, minutesLater(-30), "ONLINE", 1);
        long overlapping = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long after = createSlot(mentor, minutesLater(30), "ONLINE", 1);
        long elsewhere = createSlot(mentorWithProfile(), NEXT_WEEK, "ONLINE", 1);
        long bookingId = createBooking(student, elsewhere);

        assertEquals(List.of(before, after), openTimes(student));
        assertEquals(List.of(before, overlapping, after), openTimes(studentWithProfile()));
        book(student, overlapping).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already have a booking at that time"));

        doPost("/api/bookings/" + bookingId + "/cancel", student, Map.of()).andExpect(status().isOk());
        assertEquals(List.of(before, overlapping, after), openTimes(student));
    }

    @Test
    void timesOverlappingASessionTheStudentTeaches_areHidden_dropInsIncluded_untilItIsCancelled() throws Exception {
        Mentor tutor = approvedStudentTutor();
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(1);
        long morning = createSlot(mentor, at(day, 9), "ONLINE", 1);
        long midday = createSlot(mentor, at(day, 12), "ONLINE", 1);
        long evening = createSlot(mentor, at(day, 18), "ONLINE", 1);
        long teaching = createSlot(tutor, at(day, 9), "ONLINE", 1);
        Session admin = admin();
        publishDropIns(tutor, approvedCourse(admin, tutor, createSubject(admin, uniqueSubject()), "151"), day, "12:00", "12:30");

        assertEquals(List.of(evening), openTimes(tutor.session()));
        book(tutor.session(), morning).andExpect(status().isConflict());

        doPost("/api/availability/slots/" + teaching + "/cancel", tutor.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());
        assertEquals(List.of(morning, evening), openTimes(tutor.session()));
        assertEquals(List.of(morning, midday, evening), openTimes(student));
    }

    @Test
    void timesRightBeforeAndAfterASessionTheStudentTeaches_areStillOffered() throws Exception {
        Mentor tutor = approvedStudentTutor();
        long before = createSlot(mentor, minutesLater(-30), "ONLINE", 1);
        createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long after = createSlot(mentor, minutesLater(30), "ONLINE", 1);
        createSlot(tutor, NEXT_WEEK, "ONLINE", 1);

        assertEquals(List.of(before, after), openTimes(tutor.session()));
    }

    private static Instant at(LocalDate day, int hour) {
        return day.atTime(hour, 0).atZone(CAMPUS).toInstant();
    }
}
