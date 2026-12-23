package com.taskmentor.taskmentor.api;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class QueryCountTest extends HoursTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void countQueries() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
    }

    @AfterEach
    void stopCounting() {
        statistics.setStatisticsEnabled(false);
    }

    private long queriesFor(String url, Session as) throws Exception {
        statistics.clear();
        doGet(url, as).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private Mentor mentorNamed(String lastName, int tasks) throws Exception {
        Mentor mentor = mentorWithProfile();
        doPut("/api/mentors/profile", mentor.session(), Map.of("firstName", "Mia", "lastName", lastName,
                "standing", "PROFESSIONAL", "roleTitle", "Engineer", "company", "Acme")).andExpect(status().isOk());
        for (int i = 0; i < tasks; i++) {
            createTask(mentor.session());
        }
        return mentor;
    }

    @Test
    void searchingMentors_takesOneQuery_howeverManyThereAre() throws Exception {
        for (int tasks = 0; tasks < 5; tasks++) {
            mentorNamed("Querycount", tasks);
        }

        Session admin = admin();
        long subjectId = createSubject(admin, uniqueSubject());
        for (String number : new String[]{"101", "151"}) {
            approvedCourse(admin, mentorNamed("Querycount", 1), subjectId, number);
        }

        assertEquals(1, queriesFor("/api/mentors/search", null));
        assertEquals(1, queriesFor("/api/mentors/search?keyword=querycount", null));
        assertEquals(1, queriesFor("/api/mentors/search?subjectId=" + subjectId, null));
    }

    @Test
    void theTutorDirectory_takesNoExtraQueriesForMoreTutorsSessionsOrCourses() throws Exception {
        Session admin = admin();
        Session student = studentWithProfile();
        long subjectId = createSubject(admin, uniqueSubject());
        String directory = "/api/mentors/directory?subjectId=" + subjectId;
        List<Long> counts = new ArrayList<>();
        for (int tutors = 1; tutors <= 6; tutors++) {
            Mentor mentor = mentorNamed("Directory", tutors);
            long courseId = approvedCourse(admin, mentor, subjectId, "151");
            long slotId = createSlot(mentor, Duration.ofDays(tutors), "ONLINE", 3);
            doPut("/api/availability/slots/" + slotId + "/topics", mentor.session(),
                    Map.of("scope", "SESSION", "courseIds", List.of(courseId))).andExpect(status().isOk());
            publishDropIns(mentor, courseId, LocalDate.now(CAMPUS).plusWeeks(2), "09:00", "10:00");
            counts.add(queriesFor(directory, student));
        }

        assertEquals(1, Set.copyOf(counts).size(), counts.toString());
        doGet(directory, student).andExpect(jsonPath("$.tutors.length()").value(6))
                .andExpect(jsonPath("$.tutors[5].nextDropIn.courses.length()").value(1));
    }

    @Test
    void searchingMentors_listsEachOnce_withTheirTasks_evenWithoutAny() throws Exception {
        mentorNamed("Listedonce", 0);
        mentorNamed("Listedonce", 3);

        doGet("/api/mentors/search?keyword=listedonce", null)
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.tasks.length() == 0)]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.tasks.length() == 3)]").isNotEmpty());
    }

    @Test
    void authenticating_loadsOnlyTheUserAndTheirRoles() throws Exception {
        Session student = studentWithProfile();
        int bookingListQuery = 1;

        assertEquals(2 + bookingListQuery, queriesFor("/api/bookings/student", student));
    }

    @Test
    void listingBookings_takesNoExtraQueriesForTheirCourses() throws Exception {
        Session admin = admin();
        Session student = studentWithProfile();
        Mentor mentor = mentorWithProfile();
        createBooking(student, createSlot(mentor, Duration.ofDays(7), "ONLINE", 1), createTask(mentor.session()));
        long withoutCourses = queriesFor("/api/bookings/student", student);
        for (int day = 8; day < 11; day++) {
            long courseId = approvedCourse(admin, mentor, createSubject(admin, uniqueSubject()), "151");
            createBooking(student, createSlot(mentor, Duration.ofDays(day), "ONLINE", 1), tutoringTask(courseId));
        }

        assertEquals(withoutCourses, queriesFor("/api/bookings/student", student));
    }

    @Test
    void listingSessions_takesNoExtraQueriesForTheirCourses() throws Exception {
        Session admin = admin();
        Session student = studentWithProfile();
        Mentor mentor = mentorWithProfile();
        long courseId = approvedCourse(admin, mentor, createSubject(admin, uniqueSubject()), "151");
        List<String> lists = List.of("/api/availability/slots", "/api/mentors/" + mentor.mentorId() + "/slots");
        List<Long> counts = new ArrayList<>();
        for (int day = 7; day < 11; day++) {
            long slotId = createSlot(mentor, Duration.ofDays(day), "ONLINE", 3);
            doPut("/api/availability/slots/" + slotId + "/topics", mentor.session(),
                    Map.of("scope", "SESSION", "courseIds", List.of(courseId))).andExpect(status().isOk());
            counts.add(queriesFor(lists.get(0), mentor.session()));
            counts.add(queriesFor(lists.get(1), student));
        }

        assertEquals(counts.subList(0, 2), counts.subList(6, 8));
    }

    @Test
    void theHoursReport_takesNoExtraQueriesForMoreSessions() throws Exception {
        String report = "/api/reports/hours?from=" + LocalDate.now(CAMPUS).minusDays(7) + "&to=" + LocalDate.now(CAMPUS);
        logged(maya, math151Task, 30, studentWithProfile(), studentWithProfile());
        logDropIn(dropInWithCheckIns(studentWithProfile()), 30, 2).andExpect(status().isCreated());
        long few = queriesFor(report, maya.session());

        logged(maya, math151Task, 30, studentWithProfile());
        logged(maya, math151Task, 30, studentWithProfile(), studentWithProfile());
        logDropIn(dropInWithCheckIns(studentWithProfile(), studentWithProfile()), 30, 1).andExpect(status().isCreated());

        assertEquals(few, queriesFor(report, maya.session()));
    }
}
