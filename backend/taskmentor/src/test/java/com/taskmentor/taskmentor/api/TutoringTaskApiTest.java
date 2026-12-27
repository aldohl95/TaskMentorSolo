package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TutoringTaskApiTest extends IntegrationTest {

    private static final Duration NEXT_WEEK = Duration.ofDays(7);

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;
    private Mentor mentor;
    private String subject;
    private long subjectId;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        mentor = mentorWithProfile();
        subject = uniqueSubject();
        subjectId = createSubject(admin, subject);
    }

    private static Map<String, Object> task(String title, String category) {
        return Map.of("title", title, "description", "Changed", "duration", 60, "category", category);
    }

    private ResultActions search(String filter) throws Exception {
        return doGet("/api/mentors/directory" + filter, studentWithProfile()).andExpect(status().isOk());
    }

    private static Integer[] ids(Mentor... mentors) {
        return Arrays.stream(mentors).map(mentor -> (int) mentor.mentorId()).toArray(Integer[]::new);
    }

    @Test
    void aDeletedTask_isGoneFromEveryList_butOldBookingsKeepItsName() throws Exception {
        Session student = studentWithProfile();
        long taskId = createTask(mentor.session());
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), taskId);

        doDelete("/api/tasks/" + taskId, mentor.session()).andExpect(status().isNoContent());

        String listed = "$[?(@.taskId == " + taskId + ")]";
        for (String url : List.of("/api/tasks", "/api/tasks/mentor/" + mentor.mentorId(),
                "/api/tasks/category/RESUME_REVIEW")) {
            doGet(url, student).andExpect(jsonPath(listed).isEmpty());
        }
        doGet("/api/tasks/" + taskId, student).andExpect(status().isNotFound());
        doGet("/api/mentors/profile", mentor.session()).andExpect(jsonPath("$.tasks").isEmpty());
        doGet("/api/mentors/" + mentor.mentorId() + "/profile", studentWithProfile()).andExpect(jsonPath("$.tasks").isEmpty());
        search("?keyword=acme&size=500").andExpect(
                jsonPath("$.tutors[?(@.mentor.mentorId == " + mentor.mentorId() + ")].mentor.tasks[*]").isEmpty());
        doPut("/api/tasks/" + taskId, mentor.session(), task("Back", "RESUME_REVIEW")).andExpect(status().isNotFound());
        doGet("/api/bookings/" + bookingId, student).andExpect(jsonPath("$.status").value("BOOKED"))
                .andExpect(jsonPath("$.task.title").value("Resume Review"));

        long slotId = createSlot(mentor, Duration.ofDays(8), "ONLINE", 1);
        doPost("/api/bookings", student, Map.of("slotId", slotId, "taskId", taskId)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This mentor no longer offers that task"));
        assertEquals(0, jdbc.queryForObject("SELECT booked_count FROM slots WHERE slot_id = ?", Integer.class, slotId));
    }

    @Test
    void approvingACourse_createsOneTask_thatStudentsCanBook() throws Exception {
        long courseId = approvedCourse(admin, mentor, subjectId, "151");
        doPost("/api/admin/courses/" + courseId + "/approve", admin, Map.of()).andExpect(status().isOk());

        doGet("/api/mentors/" + mentor.mentorId() + "/profile", studentWithProfile())
                .andExpect(jsonPath("$.tasks.length()").value(1))
                .andExpect(jsonPath("$.tasks[0].title").value("Tutoring: " + subject + " 151"))
                .andExpect(jsonPath("$.tasks[0].description").value("Help with " + subject + " 151"))
                .andExpect(jsonPath("$.tasks[0].duration").value(30))
                .andExpect(jsonPath("$.tasks[0].category").value("TUTORING"))
                .andExpect(jsonPath("$.tasks[0].course.subjectId").value(subjectId))
                .andExpect(jsonPath("$.tasks[0].course.subject").value(subject))
                .andExpect(jsonPath("$.tasks[0].course.number").value("151"));
        createBooking(studentWithProfile(), createSlot(mentor, NEXT_WEEK, "ONLINE", 1), tutoringTask(courseId));
    }

    @Test
    void tutoringTasks_cannotBeMadeRetitledOrDeletedByHand() throws Exception {
        long taskId = tutoringTask(approvedCourse(admin, mentor, subjectId, "151"));
        long ordinary = createTask(mentor.session());

        doPost("/api/tasks", mentor.session(), task("Math 280", "TUTORING")).andExpect(status().isBadRequest());
        doPut("/api/tasks/" + ordinary, mentor.session(), task("Math 280", "TUTORING"))
                .andExpect(status().isBadRequest());
        doDelete("/api/tasks/" + taskId, mentor.session()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Drop the course to stop offering this"));
        doPut("/api/tasks/" + taskId, mentor.session(), task("Math 280", "CAREER_ADVICE")).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Tutoring: " + subject + " 151"))
                .andExpect(jsonPath("$.category").value("TUTORING"))
                .andExpect(jsonPath("$.description").value("Changed"))
                .andExpect(jsonPath("$.duration").value(60));
    }

    @Test
    void renamingASubject_renamesItsTasks_evenOnBookings() throws Exception {
        Session student = studentWithProfile();
        long taskId = tutoringTask(approvedCourse(admin, mentor, subjectId, "151"));
        long otherTask = tutoringTask(approvedCourse(admin, mentor, createSubject(admin, uniqueSubject()), "9"));
        String otherTitle = jdbc.queryForObject("SELECT title FROM tasks WHERE task_id = ?", String.class, otherTask);
        long bookingId = createBooking(student, createSlot(mentor, NEXT_WEEK, "ONLINE", 1), taskId);
        String renamed = uniqueSubject();

        doPut("/api/admin/subjects/" + subjectId + "/name", admin, Map.of("name", renamed)).andExpect(status().isOk());
        doPut("/api/admin/subjects/" + subjectId + "/retired", admin, Map.of("retired", true))
                .andExpect(status().isOk());

        doGet("/api/bookings/" + bookingId, student)
                .andExpect(jsonPath("$.task.title").value("Tutoring: " + renamed + " 151"));
        assertEquals(otherTitle, jdbc.queryForObject("SELECT title FROM tasks WHERE task_id = ?", String.class,
                otherTask));
        search("?subjectId=" + subjectId).andExpect(jsonPath("$.tutors.length()").value(1));
    }

    @Test
    void theFilter_findsOnlyMentorsApprovedForThatSubjectOrCourse() throws Exception {
        Mentor tutors151 = waitingMentor(Map.of("firstName", "Maya", "lastName", "Peer", "standing", "STUDENT",
                "major", "History", "gradYear", 2027));
        setApproval(tutors151, "APPROVED", null);
        approvedCourse(admin, tutors151, subjectId, "151");
        approvedCourse(admin, tutors151, subjectId, "101");
        approvedCourse(admin, mentor, subjectId, "101");
        approvedCourse(admin, mentor, createSubject(admin, uniqueSubject()), "151");
        askForCourse(mentor, subjectId, "151");
        Mentor majorsInIt = waitingMentor(Map.of("firstName", "Leo", "lastName", "Peer", "standing", "STUDENT",
                "major", subject, "gradYear", 2027));
        setApproval(majorsInIt, "APPROVED", null);

        search("?subjectId=" + subjectId)
                .andExpect(jsonPath("$.tutors[*].mentor.mentorId", containsInAnyOrder(ids(tutors151, mentor))));
        search("?subjectId=" + subjectId + "&courseNumber=151")
                .andExpect(jsonPath("$.tutors[*].mentor.mentorId", containsInAnyOrder(ids(tutors151))));
        search("?subjectId=" + subjectId + "&courseNumber=101&keyword=acme")
                .andExpect(jsonPath("$.tutors[*].mentor.mentorId", containsInAnyOrder(ids(mentor))));
        search("?subjectId=" + subjectId + "&keyword=nobodyhasthis").andExpect(jsonPath("$.tutors").isEmpty());
        search("?subjectId=" + subjectId + "&courseNumber=999").andExpect(jsonPath("$.tutors").isEmpty());
        search("?subjectId=" + subjectId + "&courseNumber=1-51").andExpect(jsonPath("$.tutors.length()").value(1));
        search("?subjectId=" + subjectId + "&courseNumber=").andExpect(jsonPath("$.tutors.length()").value(2));
        doGet("/api/mentors/directory?courseNumber=151", studentWithProfile()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Choose a subject for that course number"));
    }

    @Test
    void theDropdowns_listOnlyCoursesWithAnActiveTutor_inNumberOrder() throws Exception {
        for (String number : List.of("151", "101L", "9", "101", "B2")) {
            approvedCourse(admin, mentor, subjectId, number);
        }
        approvedCourse(admin, mentorWithProfile(), subjectId, "101");
        askForCourse(mentor, subjectId, "200");
        long refused = askForCourse(mentor, subjectId, "250");
        doPost("/api/admin/courses/" + refused + "/refuse", admin, Map.of("reason", "No")).andExpect(status().isOk());
        Mentor removed = mentorWithProfile();
        long removedOnly = createSubject(admin, uniqueSubject());
        approvedCourse(admin, removed, subjectId, "300");
        approvedCourse(admin, removed, removedOnly, "300");
        setApproval(removed, "REMOVED", "Complaints");

        doGet("/api/subjects/tutored", studentWithProfile()).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.subjectId == " + subjectId + ")].name").value(subject))
                .andExpect(jsonPath("$[?(@.subjectId == " + subjectId + ")].courseNumbers[*]",
                        contains("9", "101", "101L", "151", "B2")))
                .andExpect(jsonPath("$[?(@.subjectId == " + removedOnly + ")]").isEmpty());
        search("?subjectId=" + removedOnly).andExpect(jsonPath("$.tutors").isEmpty());

        setApproval(removed, "APPROVED", null);
        search("?subjectId=" + removedOnly).andExpect(jsonPath("$.tutors[0].mentor.tasks.length()").value(2));
    }
}
