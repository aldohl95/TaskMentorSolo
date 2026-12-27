package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CourseApprovalApiTest extends IntegrationTest {

    private static final String REASON = "Please show your grade";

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

    private ResultActions ask(Session as, long subjectId, String number) throws Exception {
        return doPost("/api/mentors/courses", as, Map.of("subjectId", subjectId, "number", number));
    }

    private ResultActions approve(Session as, long courseId) throws Exception {
        return doPost("/api/admin/courses/" + courseId + "/approve", as, Map.of());
    }

    private ResultActions refuse(Session as, long courseId, String reason) throws Exception {
        return doPost("/api/admin/courses/" + courseId + "/refuse", as, Map.of("reason", reason));
    }

    private ResultActions rename(Session as, long subjectId, String name) throws Exception {
        return doPut("/api/admin/subjects/" + subjectId + "/name", as, Map.of("name", name));
    }

    private ResultActions retire(Session as, long subjectId, boolean retired) throws Exception {
        return doPut("/api/admin/subjects/" + subjectId + "/retired", as, Map.of("retired", retired));
    }

    private void assertMyCourse(Mentor mentor, long courseId, String status, String reason) throws Exception {
        String course = "$[?(@.courseId == " + courseId + ")].";
        doGet("/api/mentors/courses", mentor.session()).andExpect(status().isOk())
                .andExpect(jsonPath(course + "status").value(status))
                .andExpect(jsonPath(course + "reason").value(reason));
    }

    private static String waiting(long courseId) {
        return "$[?(@.courseId == " + courseId + ")]";
    }

    @Test
    void theSameSubject_cannotBeAddedTwice_whateverTheCapitalsOrSpaces() throws Exception {
        doPost("/api/admin/subjects", admin, Map.of("name", " " + subject.toUpperCase() + " "))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("That subject is already on the list"));
        long other = createSubject(admin, uniqueSubject());
        rename(admin, other, subject.toLowerCase()).andExpect(status().isConflict());

        rename(admin, subjectId, subject.toUpperCase()).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(subject.toUpperCase()));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    void aSubjectName_has1To100Characters(int length) throws Exception {
        doPost("/api/admin/subjects", admin, Map.of("name", "x".repeat(length))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void theLongestSubjectAndCourse_canStillBeOffered() throws Exception {
        long longest = createSubject(admin, (uniqueSubject() + "x".repeat(100)).substring(0, 100));

        approvedCourse(admin, mentor, longest, "ABCDE12345");
    }

    @Test
    void renamingAndRetiring_neverUndoEachOther() throws Exception {
        String renamed = uniqueSubject();
        rename(admin, subjectId, renamed).andExpect(status().isOk());
        retire(admin, subjectId, true).andExpect(status().isOk()).andExpect(jsonPath("$.name").value(renamed));
        rename(admin, subjectId, subject).andExpect(status().isOk()).andExpect(jsonPath("$.retired").value(true));
        doPut("/api/admin/subjects/" + subjectId + "/retired", admin, Map.of()).andExpect(status().isBadRequest());
    }

    @Test
    void aRetiredSubject_takesNoNewRequests_untilItIsBroughtBack() throws Exception {
        long waitingCourse = askForCourse(mentor, subjectId, "101");
        retire(admin, subjectId, true).andExpect(status().isOk());

        ask(mentor.session(), subjectId, "151").andExpect(status().isConflict());
        doGet("/api/subjects", mentor.session())
                .andExpect(jsonPath("$[?(@.subjectId == " + subjectId + ")]").isEmpty());
        doGet("/api/admin/subjects", admin)
                .andExpect(jsonPath("$[?(@.subjectId == " + subjectId + ")].retired").value(true));
        approve(admin, waitingCourse).andExpect(status().isOk());

        retire(admin, subjectId, false).andExpect(status().isOk());
        ask(mentor.session(), subjectId, "151").andExpect(status().isCreated());
    }

    @ParameterizedTest
    @CsvSource({"1-51, 151", "' 151 ', 151", "101l, 101L", "ABCDE12345, ABCDE12345"})
    void aCourseNumber_isTidied(String typed, String saved) throws Exception {
        ask(mentor.session(), subjectId, typed).andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(saved))
                .andExpect(jsonPath("$.subject").value(subject))
                .andExpect(jsonPath("$.status").value("WAITING"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " - ", "12345678901", "15.1", "é1"})
    void aCourseNumber_isOneToTenLettersOrNumbers(String typed) throws Exception {
        ask(mentor.session(), subjectId, typed).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.number").exists());
    }

    @Test
    void mentorsCanAskBeforeTheyAreApproved_butNotOnceRemoved() throws Exception {
        Mentor waitingMentor = waitingMentor(PROFESSIONAL);
        Mentor refused = waitingMentor(PROFESSIONAL);
        setApproval(refused, "REFUSED", "Who are you?");
        Mentor removed = mentorWithProfile();
        setApproval(removed, "REMOVED", "Complaints");

        ask(waitingMentor.session(), subjectId, "151").andExpect(status().isCreated());
        ask(refused.session(), subjectId, "151").andExpect(status().isCreated());
        ask(removed.session(), subjectId, "151").andExpect(status().isConflict());
        ask(register("MENTOR"), subjectId, "151").andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Complete your mentor profile before asking for a course"));
        ask(mentor.session(), 999_999, "151").andExpect(status().isNotFound());
    }

    @Test
    void theSameCourse_cannotBeAskedForTwice() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");
        ask(mentor.session(), subjectId, "1 51").andExpect(status().isConflict());

        approve(admin, courseId).andExpect(status().isOk());
        ask(mentor.session(), subjectId, "151").andExpect(status().isConflict());

        ask(mentorWithProfile().session(), subjectId, "151").andExpect(status().isCreated());
    }

    @Test
    void aWaitingMentorsCourses_areOnTheirCard_andJoinTheListOnceTheyAreApproved() throws Exception {
        Mentor newMentor = waitingMentor(PROFESSIONAL);
        long courseId = askForCourse(newMentor, subjectId, "151");
        String card = "$[?(@.mentorId == " + newMentor.mentorId() + ")].courses[0].";

        doGet("/api/admin/mentors?status=WAITING", admin)
                .andExpect(jsonPath(card + "subject").value(subject))
                .andExpect(jsonPath(card + "number").value("151"));
        doGet("/api/admin/courses", admin).andExpect(jsonPath(waiting(courseId)).isEmpty());
        approve(admin, courseId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Approve this mentor before their courses"));

        setApproval(newMentor, "APPROVED", null);

        doGet("/api/admin/courses", admin)
                .andExpect(jsonPath(waiting(courseId) + ".email").value(newMentor.session().email()));
        approve(admin, courseId).andExpect(status().isOk());
        doGet("/api/admin/courses", admin).andExpect(jsonPath(waiting(courseId)).isEmpty());
    }

    @Test
    void courses_areListedInNumberOrder() throws Exception {
        for (String number : List.of("151", "9", "101")) {
            approvedCourse(admin, mentor, subjectId, number);
        }

        assertEquals(List.of("9", "101", "151"),
                body(doGet("/api/mentors/courses", mentor.session())).findValuesAsText("number"));
        doGet("/api/admin/mentors?status=APPROVED", admin).andExpect(
                jsonPath("$[?(@.mentorId == " + mentor.mentorId() + ")].courses[*].number", contains("9", "101", "151")));
    }

    @Test
    void theRequestList_isLongestWaitingFirst_andCountsApprovedTutors() throws Exception {
        approvedCourse(admin, mentorWithProfile(), subjectId, "151");
        approvedCourse(admin, mentorWithProfile(), subjectId, "101");
        long later = askForCourse(mentor, subjectId, "151");
        long earlier = askForCourse(mentor, subjectId, "115");
        jdbc.update("UPDATE mentor_courses SET requested_at = now() - interval '2 days' WHERE course_id = ?", earlier);

        String list = doGet("/api/admin/courses", admin)
                .andExpect(jsonPath(waiting(later) + ".approvedTutors").value(1))
                .andExpect(jsonPath(waiting(earlier) + ".approvedTutors").value(0))
                .andReturn().getResponse().getContentAsString();

        assertEquals(List.of(earlier, later), objectMapper.readTree(list).findValues("courseId").stream()
                .map(id -> id.asLong()).filter(List.of(earlier, later)::contains).toList());
    }

    @Test
    void approving_recordsWhoDecided_andTwiceChangesNothing() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");
        approve(admin, courseId).andExpect(status().isOk());
        Map<String, Object> first = jdbc.queryForMap("SELECT * FROM mentor_courses WHERE course_id = ?", courseId);

        approve(admin(), courseId).andExpect(status().isOk());

        assertEquals(admin.userId(), first.get("reviewed_by"));
        assertNotNull(first.get("reviewed_at"));
        assertEquals(first, jdbc.queryForMap("SELECT * FROM mentor_courses WHERE course_id = ?", courseId));
        assertMyCourse(mentor, courseId, "APPROVED", null);
    }

    @Test
    void refusing_tellsOnlyTheMentorWhy_andTheyCanAskAgain() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");

        refuse(admin, courseId, REASON).andExpect(status().isOk());

        assertMyCourse(mentor, courseId, "REFUSED", REASON);
        for (String url : List.of("/api/mentors/directory?size=500", "/api/mentors/" + mentor.mentorId() + "/profile",
                "/api/subjects/tutored")) {
            doGet(url, studentWithProfile()).andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(REASON))));
        }
        approve(admin, courseId).andExpect(status().isConflict());

        ask(mentor.session(), subjectId, "151").andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(courseId));
        assertMyCourse(mentor, courseId, "WAITING", null);
        approve(admin, courseId).andExpect(status().isOk());
        refuse(admin, courseId, REASON).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 501})
    void refusing_needsAReasonOfAtMost500Characters(int length) throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");
        refuse(admin, courseId, "x".repeat(length)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.reason").exists());
        refuse(admin, courseId, "x".repeat(500)).andExpect(status().isOk());
    }

    @Test
    void aCancelledRequest_cannotBeApproved_andCanBeAskedAgain() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "115");

        doDelete("/api/mentors/courses/" + courseId, mentor.session()).andExpect(status().isNoContent());

        doGet("/api/mentors/courses", mentor.session()).andExpect(jsonPath("$").isEmpty());
        approve(admin, courseId).andExpect(status().isConflict());
        doDelete("/api/mentors/courses/" + courseId, mentor.session()).andExpect(status().isConflict());
        ask(mentor.session(), subjectId, "115").andExpect(status().isCreated());
    }

    @Test
    void anApprovedCourse_isNotCancelledLikeARequest() throws Exception {
        long courseId = approvedCourse(admin, mentor, subjectId, "151");

        doDelete("/api/mentors/courses/" + courseId, mentor.session()).andExpect(status().isConflict());

        assertMyCourse(mentor, courseId, "APPROVED", null);
    }

    @Test
    void onlyAdminsDecide_andMentorsTouchOnlyTheirOwnCourses() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");
        for (Session someone : List.of(studentWithProfile(), mentor.session())) {
            approve(someone, courseId).andExpect(status().isForbidden());
            refuse(someone, courseId, REASON).andExpect(status().isForbidden());
            doGet("/api/admin/courses", someone).andExpect(status().isForbidden());
            doGet("/api/admin/subjects", someone).andExpect(status().isForbidden());
            doPost("/api/admin/subjects", someone, Map.of("name", "Mine")).andExpect(status().isForbidden());
            rename(someone, subjectId, "Mine").andExpect(status().isForbidden());
            retire(someone, subjectId, true).andExpect(status().isForbidden());
        }
        ask(studentWithProfile(), subjectId, "151").andExpect(status().isForbidden());
        doDelete("/api/mentors/courses/" + courseId, mentorWithProfile().session()).andExpect(status().isNotFound());
        approve(null, courseId).andExpect(status().isUnauthorized());
        approve(admin, 999_999).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Course not found"));

        assertMyCourse(mentor, courseId, "WAITING", null);
    }

    @Test
    void askingOrApprovingDuringARemoval_isRefused() throws Exception {
        long courseId = askForCourse(mentor, subjectId, "151");
        Mentor other = mentorWithProfile();
        String removal = "approval_status = 'REMOVED', refusal_reason = 'Complaints'";

        assertEquals(409, duringAnUncommitted(removal, mentor, () -> approve(admin, courseId))
                .get(10, TimeUnit.SECONDS));
        assertEquals(409, duringAnUncommitted(removal, other, () -> ask(other.session(), subjectId, "151"))
                .get(10, TimeUnit.SECONDS));

        assertMyCourse(mentor, courseId, "WAITING", null);
        doGet("/api/mentors/courses", other.session()).andExpect(jsonPath("$").isEmpty());
    }
}
