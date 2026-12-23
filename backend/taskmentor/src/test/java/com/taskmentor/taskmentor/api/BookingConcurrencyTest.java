package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class BookingConcurrencyTest extends IntegrationTest {

    private static final int ROUNDS = 10;
    private static final Duration NEXT_WEEK = Duration.ofDays(7);
    private static final ExecutorService POOL = Executors.newFixedThreadPool(6);

    @Autowired
    private JdbcTemplate jdbc;

    @AfterAll
    static void stopPool() {
        POOL.shutdown();
    }

    private <T extends Comparable<T>> List<T> allAtOnce(List<Callable<T>> requests) throws Exception {
        CyclicBarrier start = new CyclicBarrier(requests.size());
        List<Future<T>> running = new ArrayList<>();
        for (Callable<T> request : requests) {
            running.add(POOL.submit(() -> {
                start.await();
                return request.call();
            }));
        }
        List<T> results = new ArrayList<>();
        for (Future<T> result : running) {
            results.add(result.get());
        }
        Collections.sort(results);
        return results;
    }

    private Callable<Integer> book(Session student, long slotId) {
        return () -> doPost("/api/bookings", student, Map.of("slotId", slotId)).andReturn().getResponse().getStatus();
    }

    private Callable<Integer> bookTask(Session student, long slotId, long taskId) {
        return () -> doPost("/api/bookings", student, Map.of("slotId", slotId, "taskId", taskId))
                .andReturn().getResponse().getStatus();
    }

    private Callable<Integer> cancel(Session student, long bookingId) {
        return () -> doPost("/api/bookings/" + bookingId + "/cancel", student, Map.of())
                .andReturn().getResponse().getStatus();
    }

    private void assertBookedCount(int expected, long slotId) {
        assertEquals(expected, jdbc.queryForObject(
                "SELECT booked_count FROM slots WHERE slot_id = ?", Integer.class, slotId));
        assertEquals(expected, jdbc.queryForObject(
                "SELECT count(*) FROM bookings WHERE slot_id = ? AND status = 'BOOKED'", Integer.class, slotId));
    }

    @Test
    void lastSeat_goesToExactlyOneStudent() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            long slotId = createSlot(mentorWithProfile(), NEXT_WEEK, "IN_PERSON", 2);
            List<Callable<Integer>> requests = new ArrayList<>();
            for (int i = 0; i < 6; i++) {
                requests.add(book(studentWithProfile(), slotId));
            }

            assertEquals(List.of(201, 201, 409, 409, 409, 409), allAtOnce(requests));
            assertBookedCount(2, slotId);
        }
    }

    @Test
    void eighthBooking_isGivenOnce_whenTwoSlotsAreBookedAtOnce() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Session student = studentWithProfile();
            Mentor mentor = mentorWithProfile();
            for (int day = 1; day <= 7; day++) {
                createBooking(student, createSlot(mentor, Duration.ofDays(day), "IN_PERSON", 1));
            }
            long first = createSlot(mentor, Duration.ofDays(8), "IN_PERSON", 1);
            long second = createSlot(mentor, Duration.ofDays(9), "IN_PERSON", 1);

            assertEquals(List.of(201, 409), allAtOnce(List.of(book(student, first), book(student, second))));
        }
    }

    @Test
    void overlappingSlots_bookedAtOnce_giveOneBooking() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Session student = studentWithProfile();
            Instant start = Instant.now().plus(NEXT_WEEK);
            long first = createSlot(mentorWithProfile(), start, "IN_PERSON", 1);
            long second = createSlot(mentorWithProfile(), start.plus(Duration.ofMinutes(15)), "IN_PERSON", 1);

            assertEquals(List.of(201, 409), allAtOnce(List.of(book(student, first), book(student, second))));
        }
    }

    @Test
    void doubleCancel_freesOneSeat() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Session student = studentWithProfile();
            long slotId = createSlot(mentorWithProfile(), NEXT_WEEK, "IN_PERSON", 2);
            createBooking(studentWithProfile(), slotId);
            long bookingId = createBooking(student, slotId);

            assertEquals(List.of(200, 200), allAtOnce(List.of(cancel(student, bookingId), cancel(student, bookingId))));
            assertBookedCount(1, slotId);
        }
    }

    @Test
    void bookingAndCancellingTheSameSlotsAtOnce_neverDeadlocks() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Session first = studentWithProfile();
            Session second = studentWithProfile();
            Mentor mentor = mentorWithProfile();
            long slotA = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 2);
            long slotB = createSlot(mentor, Duration.ofDays(8), "IN_PERSON", 2);
            long firstOnA = createBooking(first, slotA);
            long secondOnB = createBooking(second, slotB);

            assertEquals(List.of(200, 200, 201, 201), allAtOnce(List.of(
                    cancel(first, firstOnA), book(first, slotB), cancel(second, secondOnB), book(second, slotA))));
            assertBookedCount(1, slotA);
            assertBookedCount(1, slotB);
        }
    }

    @Test
    void mentorCancellingWhileStudentsBookAndCancel_neverDeadlocks_andLeavesNoSeatTaken() throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            Session leaving = studentWithProfile();
            Session joining = studentWithProfile();
            long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 3);
            long leavingBooking = createBooking(leaving, slotId);
            Callable<Integer> mentorCancels = () -> doPost("/api/availability/slots/" + slotId + "/cancel",
                    mentor.session(), Map.of("reason", "I am ill")).andReturn().getResponse().getStatus();

            List<Integer> statuses = allAtOnce(List.of(
                    mentorCancels, cancel(leaving, leavingBooking), book(joining, slotId)));

            assertEquals(List.of(200, 200), statuses.subList(0, 2));
            assertTrue(List.of(201, 409).contains(statuses.get(2)), "booking got " + statuses.get(2));
            assertBookedCount(0, slotId);
        }
    }

    @Test
    void shorteningWhileStudentsBookAndCancel_neverDeadlocks_andKeepsSeatCountsRight() throws Exception {
        LocalDate day = LocalDate.now().plusDays(14);
        Map<String, Object> hours = Map.of("dayOfWeek", day.getDayOfWeek().name(), "startTime", "10:00",
                "endTime", "11:30", "startDate", day.toString(), "endDate", day.toString(), "slotMinutes", 30,
                "capacity", 3, "mode", "ONLINE", "meetingLink", "https://meet.example.com/abc");
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            List<Long> slots = body(doPost("/api/availability", mentor.session(), hours)).get("slots")
                    .findValues("slotId").stream().map(JsonNode::asLong).toList();
            long removed = slots.get(2);
            Session leaving = studentWithProfile();
            Session joining = studentWithProfile();
            long leavingBooking = createBooking(leaving, removed);
            Callable<String> shorten = () -> "shorten " + doPost("/api/availability/slots/" + slots.get(0) + "/shorten",
                    mentor.session(), Map.of("scope", "DAY", "startTime", "10:00", "endTime", "11:00",
                            "seenBookingIds", List.of(leavingBooking), "cancelReason", "Meeting moved"))
                    .andReturn().getResponse().getStatus();
            Callable<String> leave = () -> "cancel " + cancel(leaving, leavingBooking).call();
            Callable<String> join = () -> "book " + book(joining, removed).call();

            List<String> results = allAtOnce(List.of(shorten, leave, join));

            assertTrue(List.of("book 201", "book 409").contains(results.get(0)), "got " + results);
            assertEquals("cancel 200", results.get(1));
            assertTrue(List.of("shorten 200", "shorten 409").contains(results.get(2)), "got " + results);
            int booked = jdbc.queryForObject("SELECT count(*) FROM bookings WHERE slot_id = ? AND status = 'BOOKED'",
                    Integer.class, removed);
            assertBookedCount(booked, removed);
            if ("CANCELLED".equals(jdbc.queryForObject("SELECT status FROM slots WHERE slot_id = ?", String.class,
                    removed))) {
                assertEquals(0, booked);
            }
        }
    }

    @Test
    void removingAMentorWhileStudentsBookAndCancelAndTheyPublish_leavesNothingBookedOrOpen() throws Exception {
        Session admin = admin();
        LocalDate day = LocalDate.now().plusDays(14);
        Map<String, Object> hours = Map.of("dayOfWeek", day.getDayOfWeek().name(), "startTime", "10:00",
                "endTime", "10:30", "startDate", day.toString(), "endDate", day.toString(), "slotMinutes", 30,
                "capacity", 1, "mode", "ONLINE", "meetingLink", "https://meet.example.com/abc");
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            Session leaving = studentWithProfile();
            long firstSlot = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 3);
            long secondSlot = createSlot(mentor, Duration.ofDays(8), "IN_PERSON", 3);
            long leavingBooking = createBooking(leaving, firstSlot);
            Callable<Integer> remove = () -> doPost("/api/admin/mentors/" + mentor.mentorId() + "/remove", admin,
                    Map.of("reason", "Complaints")).andReturn().getResponse().getStatus();
            Callable<Integer> publish = () -> doPost("/api/availability", mentor.session(), hours)
                    .andReturn().getResponse().getStatus();

            List<Integer> statuses = allAtOnce(List.of(remove, publish, cancel(leaving, leavingBooking),
                    book(studentWithProfile(), firstSlot), book(studentWithProfile(), secondSlot)));

            assertEquals(List.of(200, 200), statuses.subList(0, 2));
            assertTrue(List.of(201, 409).containsAll(statuses.subList(2, 5)), "got " + statuses);
            assertBookedCount(0, firstSlot);
            assertBookedCount(0, secondSlot);
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM slots WHERE mentor_id = ? AND status = 'OPEN'",
                    Integer.class, mentor.mentorId()));
        }
    }

    @Test
    void withdrawingACourseWhileStudentsBookAndCancel_neverDeadlocks_andKeepsSeatCountsRight() throws Exception {
        Session admin = admin();
        long subjectId = createSubject(admin, uniqueSubject());
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            long courseId = approvedCourse(admin, mentor, subjectId, "151");
            long taskId = tutoringTask(courseId);
            long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 6);
            Session leaving = studentWithProfile();
            long leavingBooking = createBooking(leaving, slotId);
            createBooking(studentWithProfile(), slotId, taskId);
            Callable<Integer> withdraw = () -> doPost("/api/admin/courses/" + courseId + "/withdraw", admin,
                    Map.of("reason", "Complaints")).andReturn().getResponse().getStatus();

            List<Integer> statuses = allAtOnce(List.of(withdraw, cancel(leaving, leavingBooking),
                    book(studentWithProfile(), slotId), bookTask(studentWithProfile(), slotId, taskId),
                    bookTask(studentWithProfile(), slotId, taskId)));

            assertEquals(List.of(200, 200, 201), statuses.subList(0, 3));
            assertTrue(List.of(201, 409).containsAll(statuses.subList(3, 5)), "got " + statuses);
            assertBookedCount(1, slotId);
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM bookings WHERE task_id = ? AND status = 'BOOKED'",
                    Integer.class, taskId));
        }
    }

    @Test
    void changingASessionsCoursesWhileStudentsBook_neverLeavesABookingTheMentorHasNotSeen() throws Exception {
        Session admin = admin();
        long subjectId = createSubject(admin, uniqueSubject());
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            long listed = approvedCourse(admin, mentor, subjectId, "151");
            long slotId = createSlot(mentor, NEXT_WEEK, "IN_PERSON", 6);
            Session leaving = studentWithProfile();
            long leavingBooking = createBooking(leaving, slotId, tutoringTask(listed));
            Session noTopic = studentWithProfile();
            AtomicInteger changed = new AtomicInteger();
            Callable<Integer> change = () -> {
                changed.set(doPut("/api/availability/slots/" + slotId + "/topics", mentor.session(),
                        Map.of("scope", "SESSION", "courseIds", List.of(listed), "seenBookingIds", List.of()))
                        .andReturn().getResponse().getStatus());
                return changed.get();
            };

            List<Integer> statuses = allAtOnce(List.of(change, book(noTopic, slotId), cancel(leaving, leavingBooking),
                    bookTask(studentWithProfile(), slotId, tutoringTask(listed)),
                    bookTask(studentWithProfile(), slotId, tutoringTask(listed))));

            assertEquals(1, Collections.frequency(statuses, 409), "got " + statuses);
            int uncovered = jdbc.queryForObject("SELECT count(*) FROM bookings WHERE slot_id = ? AND task_id IS NULL",
                    Integer.class, slotId);
            assertEquals(changed.get() == 200 ? 0 : 1, uncovered);
            assertBookedCount(2 + uncovered, slotId);
        }
    }

    @Test
    void aStudentTutorBookingAndPublishingTheSameHourAtOnce_getsOnlyOne() throws Exception {
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(2);
        Map<String, Object> hours = oneDayOfHours(day, "13:00", "15:00");
        for (int round = 0; round < ROUNDS; round++) {
            Session leo = approvedStudentTutor().session();
            long elsewhere = createSlot(mentorWithProfile(), day.atTime(14, 0).atZone(CAMPUS).toInstant(), "ONLINE", 1);
            Callable<Integer> publish = () -> doPost("/api/availability", leo, hours).andReturn().getResponse().getStatus();

            assertEquals(List.of(201, 409), allAtOnce(List.of(publish, book(leo, elsewhere))));
        }
    }

    @Test
    void movingWhileStudentsBookAndCancel_neverDeadlocks_andKeepsSeatCountsRight() throws Exception {
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(2);
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            List<Long> slots = body(doPost("/api/availability", mentor.session(), Map.of("dayOfWeek", day.getDayOfWeek().name(),
                    "startTime", "10:00", "endTime", "11:00", "startDate", day.toString(), "endDate", day.toString(),
                    "slotMinutes", 30, "capacity", 3, "mode", "ONLINE", "meetingLink", "https://meet.example.com/abc")))
                    .get("slots").findValues("slotId").stream().map(JsonNode::asLong).toList();
            Session leaving = studentWithProfile();
            Session joining = studentWithProfile();
            long leavingBooking = createBooking(leaving, slots.get(0));
            Callable<String> move = () -> "move " + doPost("/api/availability/slots/" + slots.get(0) + "/move",
                    mentor.session(), Map.of("scope", "DAY", "date", day.plusDays(1).toString(), "startTime", "10:00",
                            "seenBookingIds", List.of(leavingBooking))).andReturn().getResponse().getStatus();
            Callable<String> leave = () -> "cancel " + cancel(leaving, leavingBooking).call();
            Callable<String> join = () -> "book " + book(joining, slots.get(0)).call();

            List<String> results = allAtOnce(List.of(move, leave, join));

            assertTrue(List.of("book 201", "book 409").contains(results.get(0)), "got " + results);
            assertEquals("cancel 200", results.get(1));
            assertTrue(List.of("move 200", "move 409").contains(results.get(2)), "got " + results);
            int booked = jdbc.queryForObject("SELECT count(*) FROM bookings WHERE slot_id = ? AND status = 'BOOKED'",
                    Integer.class, slots.get(0));
            assertBookedCount(booked, slots.get(0));
        }
    }

    @Test
    void aStudentTutorMovingOntoAnHourWhileBookingIt_getsOnlyOne() throws Exception {
        LocalDate day = LocalDate.now(CAMPUS).plusWeeks(2);
        for (int round = 0; round < ROUNDS; round++) {
            Mentor leo = approvedStudentTutor();
            long teaching = body(doPost("/api/availability", leo.session(), oneDayOfHours(day, "13:00", "13:30")))
                    .get("slots").get(0).get("slotId").asLong();
            long elsewhere = createSlot(mentorWithProfile(), day.plusDays(1).atTime(14, 0).atZone(CAMPUS).toInstant(),
                    "ONLINE", 1);
            Callable<Integer> move = () -> doPost("/api/availability/slots/" + teaching + "/move", leo.session(),
                    Map.of("scope", "SESSION", "date", day.plusDays(1).toString(), "startTime", "14:00",
                            "seenBookingIds", List.of())).andReturn().getResponse().getStatus();

            List<Integer> results = allAtOnce(List.of(move, book(leo.session(), elsewhere)));

            assertEquals(1, results.stream().filter(code -> code < 300).count(), "got " + results);
            assertEquals(409, results.get(1));
        }
    }

    @Test
    void twoStudentsClaimingTheSameCollegeIdAtOnce_leaveOneOwner_andKeepItOutOfTheLogs(CapturedOutput output)
            throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            String id = uniqueCollegeId();
            List<Callable<String>> claims = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                Session student = studentWithoutCollegeId();
                claims.add(() -> {
                    var response = doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student",
                            "collegeId", id)).andReturn().getResponse();
                    return response.getStatus() + (response.getStatus() == 409 ? " " + objectMapper
                            .readTree(response.getContentAsString()).get("detail").asText() : "");
                });
            }
            List<String> results = allAtOnce(claims);

            assertEquals(List.of("200", "409 Another student already has that college ID"), results);
            org.junit.jupiter.api.Assertions.assertFalse(output.getAll().contains(id), "the college ID reached the logs");
        }
    }

    @Test
    void twoRegistrationsWithTheSameEmailAtOnce_keepTheEmailOutOfTheLogs(CapturedOutput output) throws Exception {
        for (int round = 0; round < ROUNDS; round++) {
            String email = "race." + java.util.UUID.randomUUID() + "@example.com";
            Callable<Integer> register = () -> doPost("/api/auth/register", null,
                    Map.of("email", email, "password", "password123", "role", "STUDENT")).andReturn().getResponse().getStatus();

            assertEquals(List.of(201, 409), allAtOnce(List.of(register, register)));
            org.junit.jupiter.api.Assertions.assertFalse(output.getAll().contains(email), "the email reached the logs");
        }
    }

    @Test
    void oneStudentCheckingInTwiceAtOnce_getsOneAttendance() throws Exception {
        Session admin = admin();
        long subjectId = createSubject(admin, uniqueSubject());
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            long courseId = approvedCourse(admin, mentor, subjectId, "151");
            var slot = publishDropIns(mentor, courseId, LocalDate.now(CAMPUS).plusWeeks(3), "09:00", "09:30").get(0);
            jdbc.update("UPDATE slots SET starts_at = now(), ends_at = now() + interval '30 minutes' WHERE slot_id = ?",
                    slot.get("slotId").asLong());
            Session student = studentWithProfile();
            Callable<String> checkIn = () -> doPost("/api/check-ins", student, Map.of("code", slot.get("checkInCode").asText()))
                    .andReturn().getResponse().getStatus() + "";

            assertEquals(List.of("200", "200"), allAtOnce(List.of(checkIn, checkIn)));
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM attendance WHERE slot_id = ?", Integer.class,
                    slot.get("slotId").asLong()));
        }
    }

    @Test
    void askingForTheSameCourseTwiceAtOnce_makesOneRequest() throws Exception {
        long subjectId = createSubject(admin(), uniqueSubject());
        for (int round = 0; round < ROUNDS; round++) {
            Mentor mentor = mentorWithProfile();
            Callable<Integer> ask = () -> doPost("/api/mentors/courses", mentor.session(),
                    Map.of("subjectId", subjectId, "number", "151")).andReturn().getResponse().getStatus();

            assertEquals(List.of(201, 409), allAtOnce(List.of(ask, ask)));
        }
    }
}
