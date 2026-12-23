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
import java.util.Map;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookingApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);

    @Autowired
    private JdbcTemplate jdbc;

    private Session student;
    private Mentor mentor;

    @BeforeEach
    void fixtures() throws Exception {
        student = studentWithProfile();
        mentor = mentorWithProfile();
    }

    private ResultActions book(Session as, long slotId) throws Exception {
        return doPost("/api/bookings", as, Map.of("slotId", slotId));
    }

    private ResultActions cancel(Session as, long bookingId) throws Exception {
        return doPost("/api/bookings/" + bookingId + "/cancel", as, Map.of());
    }

    private int bookedCount(long slotId) {
        return jdbc.queryForObject("SELECT booked_count FROM slots WHERE slot_id = ?", Integer.class, slotId);
    }

    private void startSlotIn(long slotId, Duration untilStart) {
        Instant start = Instant.now().plus(untilStart);
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(start), Timestamp.from(start.plus(Duration.ofMinutes(30))), slotId);
    }

    @Test
    void book_confirmsImmediatelyAndRevealsContactDetails() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long taskId = createTask(mentor.session());

        ResultActions result = doPost("/api/bookings", student,
                Map.of("slotId", slotId, "taskId", taskId, "studentMsg", "Hello!"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.task.taskId").value(taskId))
                .andExpect(jsonPath("$.studentMsg").value("Hello!"))
                .andExpect(jsonPath("$.meetingLink").value("https://meet.example.com/abc"))
                .andExpect(jsonPath("$.mentorEmail").value(mentor.session().email()));

        result.andExpect(header().string("Location",
                endsWith("/api/bookings/" + body(result).get("bookingId").asLong())));
        assertEquals(1, bookedCount(slotId));
    }

    @Test
    void book_withoutATask_isAllowed() throws Exception {
        book(student, createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.task").isEmpty())
                .andExpect(jsonPath("$.room").value("204"));
    }

    @Test
    void book_invalidRequests_areRejectedAndKeepTheSeatFree() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);
        long otherMentorsTask = createTask(mentorWithProfile().session());

        doPost("/api/bookings", student, Map.of("studentMsg", "hi"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.slotId").exists());
        doPost("/api/bookings", student, Map.of("slotId", slotId, "taskId", otherMentorsTask))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("That task is not offered by this mentor"));
        doPost("/api/bookings", student, Map.of("slotId", slotId, "taskId", 999999)).andExpect(status().isNotFound());
        book(student, 999999).andExpect(status().isNotFound());
        book(null, slotId).andExpect(status().isUnauthorized());
        book(mentor.session(), slotId).andExpect(status().isForbidden());
        book(register("STUDENT"), slotId).andExpect(status().isConflict());

        assertEquals(0, bookedCount(slotId));
    }

    @Test
    void book_aFullStartedOrCancelledSlot_returns409() throws Exception {
        long full = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);
        createBooking(studentWithProfile(), full);
        long started = createSlot(mentor, Duration.ofMinutes(-5), "IN_PERSON", 1);
        long cancelled = createSlot(mentor, Duration.ofDays(8), "IN_PERSON", 1);
        jdbc.update("UPDATE slots SET status = 'CANCELLED' WHERE slot_id = ?", cancelled);

        book(student, full).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session is full"));
        book(student, started).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session has already started"));
        book(student, cancelled).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));
    }

    @Test
    void book_isAllowedRightUpToTheStart() throws Exception {
        book(student, createSlot(mentor, Duration.ofMinutes(1), "IN_PERSON", 1)).andExpect(status().isCreated());
    }

    @Test
    void book_theSameSlotTwice_returns409() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 3);
        createBooking(student, slotId);

        book(student, slotId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already booked this session"));
        assertEquals(1, bookedCount(slotId));
    }

    @Test
    void book_overlappingTimes_returns409_butBackToBackIsAllowed() throws Exception {
        Instant start = Instant.now().plus(NEXT_WEEK);
        createBooking(student, createSlot(mentor, start, "IN_PERSON", 1));
        long overlapping = createSlot(mentorWithProfile(), start.plus(Duration.ofMinutes(15)), "IN_PERSON", 1);
        long backToBack = createSlot(mentorWithProfile(), start.plus(Duration.ofMinutes(30)), "IN_PERSON", 1);

        book(student, overlapping).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already have a booking at that time"));
        assertEquals(0, bookedCount(overlapping));
        book(student, backToBack).andExpect(status().isCreated());
    }

    @Test
    void book_aNinthUpcomingSession_returns409_untilOneIsOverOrCancelled() throws Exception {
        long firstSlot = createSlot(mentor, Duration.ofDays(1), "IN_PERSON", 1);
        createBooking(student, firstSlot);
        long lastBooking = 0;
        for (int day = 2; day <= 8; day++) {
            lastBooking = createBooking(student, createSlot(mentor, Duration.ofDays(day), "IN_PERSON", 1));
        }
        long ninth = createSlot(mentor, Duration.ofDays(9), "IN_PERSON", 1);
        long tenth = createSlot(mentor, Duration.ofDays(10), "IN_PERSON", 1);

        book(student, ninth).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You can have at most 8 upcoming bookings"));

        startSlotIn(firstSlot, Duration.ofHours(-2));
        book(student, ninth).andExpect(status().isCreated());
        book(student, tenth).andExpect(status().isConflict());

        cancel(student, lastBooking).andExpect(status().isOk());
        book(student, tenth).andExpect(status().isCreated());
    }

    @Test
    void userWithBothRoles_isNotOfferedAndCannotBookTheirOwnSlot() throws Exception {
        jdbc.update("INSERT INTO user_roles (user_id, role) VALUES (?, 'STUDENT')", mentor.session().userId());
        doPut("/api/students/profile", mentor.session(), Map.of("firstName", "Mia", "lastName", "Mentor"))
                .andExpect(status().isCreated());
        long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1);

        String url = "/api/mentors/" + mentor.mentorId() + "/slots";
        doGet(url, mentor.session()).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        doGet(url, student).andExpect(jsonPath("$.length()").value(1));
        book(mentor.session(), slotId).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("You cannot book your own session"));
        assertEquals(0, bookedCount(slotId));
    }

    @Test
    void cancel_freesTheSeatOnceAndHidesContactDetails() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 2);
        createBooking(studentWithProfile(), slotId);
        long bookingId = createBooking(student, slotId);

        for (int attempt = 0; attempt < 2; attempt++) {
            cancel(student, bookingId).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                    .andExpect(jsonPath("$.meetingLink").isEmpty())
                    .andExpect(jsonPath("$.mentorEmail").isEmpty());
            assertEquals(1, bookedCount(slotId));
        }
        doGet("/api/bookings/mentor", mentor.session()).andExpect(jsonPath("$.length()").value(2));
        book(student, slotId).andExpect(status().isCreated());
    }

    @Test
    void cancel_savesTheStudentAsCanceller_withAnOptionalReason() throws Exception {
        long withReason = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1));
        long withoutBody = createBooking(student, createSlot(mentor, Duration.ofDays(8), "ONLINE", 1));

        doPost("/api/bookings/" + withReason + "/cancel", student, Map.of("reason", "Exam moved"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBy").value("STUDENT"))
                .andExpect(jsonPath("$.cancelReason").value("Exam moved"));
        doGet("/api/bookings/" + withReason, mentor.session())
                .andExpect(jsonPath("$.cancelledBy").value("STUDENT"))
                .andExpect(jsonPath("$.cancelReason").value("Exam moved"));
        mockMvc.perform(authorize(post("/api/bookings/" + withoutBody + "/cancel"), student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelledBy").value("STUDENT"))
                .andExpect(jsonPath("$.cancelReason").isEmpty());

        long tooLong = createBooking(student, createSlot(mentor, Duration.ofDays(9), "ONLINE", 1));
        doPost("/api/bookings/" + tooLong + "/cancel", student, Map.of("reason", "x".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").exists());
    }

    @Test
    void contactDetails_areHiddenOnceTheSessionEnds() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        String url = "/api/bookings/" + createBooking(student, slotId);

        startSlotIn(slotId, Duration.ofMinutes(-29));
        doGet(url, student).andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingLink").isNotEmpty())
                .andExpect(jsonPath("$.mentorEmail").isNotEmpty());

        startSlotIn(slotId, Duration.ofMinutes(-31));
        doGet(url, student).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.meetingLink").isEmpty())
                .andExpect(jsonPath("$.mentorEmail").isEmpty());
        doGet("/api/bookings/student", student)
                .andExpect(jsonPath("$[0].meetingLink").isEmpty())
                .andExpect(jsonPath("$[0].mentorEmail").isEmpty());
    }

    @Test
    void mentor_seesTheStudentsEmail_onlyWhileTheBookingIsActiveAndNotOver() throws Exception {
        long slotId = createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        String url = "/api/bookings/" + createBooking(student, slotId);
        doGet(url, mentor.session()).andExpect(jsonPath("$.studentEmail").value(student.email()));
        doGet("/api/bookings/mentor", mentor.session())
                .andExpect(jsonPath("$[0].studentEmail").value(student.email()));

        startSlotIn(slotId, Duration.ofMinutes(-31));
        doGet(url, mentor.session()).andExpect(jsonPath("$.studentEmail").isEmpty());

        long cancelledSlot = createSlot(mentor, Duration.ofDays(8), "ONLINE", 1);
        long cancelled = createBooking(student, cancelledSlot);
        cancel(student, cancelled).andExpect(status().isOk());
        doGet("/api/bookings/" + cancelled, mentor.session()).andExpect(jsonPath("$.studentEmail").isEmpty());
    }

    @Test
    void mentor_seesOnlyTheStudentsName_onACancelledBooking() throws Exception {
        doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student",
                "bio", "Loves databases", "major", "Computer Science")).andExpect(status().isOk());
        long active = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1));
        long cancelled = createBooking(student, createSlot(mentor, Duration.ofDays(8), "ONLINE", 1));
        cancel(student, cancelled).andExpect(status().isOk());

        doGet("/api/bookings/" + active, mentor.session())
                .andExpect(jsonPath("$.student.bio").value("Loves databases"));
        doGet("/api/bookings/" + cancelled, mentor.session())
                .andExpect(jsonPath("$.student.firstName").value("Sam"))
                .andExpect(jsonPath("$.student.lastName").value("Student"))
                .andExpect(jsonPath("$.student.bio").isEmpty())
                .andExpect(jsonPath("$.student.major").isEmpty())
                .andExpect(jsonPath("$.startsAt").isNotEmpty());
        doGet("/api/bookings/mentor", mentor.session())
                .andExpect(jsonPath("$[1].student.firstName").value("Sam"))
                .andExpect(jsonPath("$[1].student.bio").isEmpty());
        doGet("/api/bookings/" + cancelled, student).andExpect(jsonPath("$.student.bio").value("Loves databases"));
    }

    @Test
    void cancel_needsTwoHoursInPersonAndOneHourOnline() throws Exception {
        Map<String, Duration> notice = Map.of("IN_PERSON", Duration.ofHours(2), "ONLINE", Duration.ofHours(1));
        for (String mode : notice.keySet()) {
            Duration limit = notice.get(mode);
            Session someone = studentWithProfile();
            long slotId = createSlot(mentorWithProfile(), limit.minusMinutes(1), mode, 1);
            long bookingId = createBooking(someone, slotId);

            cancel(someone, bookingId).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail")
                            .value("It is too late to cancel this booking. Email your mentor instead"));
            assertEquals(1, bookedCount(slotId));

            startSlotIn(slotId, limit.plusMinutes(1));
            cancel(someone, bookingId).andExpect(status().isOk());
            assertEquals(0, bookedCount(slotId));
        }
    }

    @Test
    void cancel_isOnlyForTheBookingsStudent() throws Exception {
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1));

        cancel(studentWithProfile(), bookingId).andExpect(status().isNotFound());
        cancel(mentor.session(), bookingId).andExpect(status().isForbidden());
        cancel(null, bookingId).andExpect(status().isUnauthorized());
        cancel(student, 999999).andExpect(status().isNotFound());
    }

    @Test
    void getBooking_isVisibleToItsStudentAndMentorOnly() throws Exception {
        String url = "/api/bookings/" + createBooking(student, createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1));

        doGet(url, student).andExpect(status().isOk());
        doGet(url, mentor.session()).andExpect(status().isOk());
        doGet(url, studentWithProfile()).andExpect(status().isNotFound());
        doGet(url, mentorWithProfile().session()).andExpect(status().isNotFound());
        doGet(url, null).andExpect(status().isUnauthorized());
        doGet("/api/bookings/999999", student).andExpect(status().isNotFound());
    }

    @Test
    void bookingLists_areScopedToTheCallerAndRole() throws Exception {
        createBooking(student, createSlot(mentor, NEXT_WEEK, "IN_PERSON", 1));

        doGet("/api/bookings/student", student).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        doGet("/api/bookings/mentor", mentor.session()).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        doGet("/api/bookings/student", studentWithProfile()).andExpect(jsonPath("$.length()").value(0));
        doGet("/api/bookings/mentor", mentorWithProfile().session()).andExpect(jsonPath("$.length()").value(0));

        doGet("/api/bookings/student", mentor.session()).andExpect(status().isForbidden());
        doGet("/api/bookings/mentor", student).andExpect(status().isForbidden());
    }

    @Test
    void bookableSlots_listOnlyWhatTheStudentCanBook_withoutTheLinkOrEmail() throws Exception {
        long open = createSlot(mentor, NEXT_WEEK, "ONLINE", 3);
        createBooking(studentWithProfile(), open);
        createBooking(student, createSlot(mentor, Duration.ofDays(8), "IN_PERSON", 2));
        createBooking(studentWithProfile(), createSlot(mentor, Duration.ofDays(9), "IN_PERSON", 1));
        createSlot(mentor, Duration.ofMinutes(-5), "IN_PERSON", 1);
        String url = "/api/mentors/" + mentor.mentorId() + "/slots";

        doGet(url, student).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].slotId").value(open))
                .andExpect(jsonPath("$[0].seatsLeft").value(2))
                .andExpect(jsonPath("$[0].cancelUntil").isNotEmpty())
                .andExpect(jsonPath("$[0].meetingLink").doesNotExist())
                .andExpect(jsonPath("$[0].mentorEmail").doesNotExist());

        doGet(url, null).andExpect(status().isUnauthorized());
        doGet(url, mentor.session()).andExpect(status().isForbidden());
        doGet("/api/mentors/999999/slots", student).andExpect(status().isNotFound());
    }

    @Test
    void aBooking_namesTheSessionItBelongsTo_forBothSides() throws Exception {
        createSlot(mentor, NEXT_WEEK, "ONLINE", 1);
        long booked = createSlot(mentor, NEXT_WEEK.plusDays(1), "ONLINE", 1);
        createBooking(student, booked);

        doGet("/api/bookings/mentor", mentor.session()).andExpect(jsonPath("$[0].slotId").value(booked));
        doGet("/api/bookings/student", student).andExpect(jsonPath("$[0].slotId").value(booked));
    }
}
