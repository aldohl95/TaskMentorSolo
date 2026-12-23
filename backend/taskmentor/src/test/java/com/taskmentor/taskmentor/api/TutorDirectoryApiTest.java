package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TutorDirectoryApiTest extends IntegrationTest {

    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired
    private JdbcTemplate jdbc;

    private int dropInsMade;
    private String company;
    private Session student;

    @BeforeEach
    void fixtures() throws Exception {
        company = "Company" + UUID.randomUUID();
        student = studentWithProfile();
    }

    private Mentor tutor(String firstName, String lastName) throws Exception {
        Map<String, Object> profile = new HashMap<>(PROFESSIONAL);
        profile.putAll(Map.of("firstName", firstName, "lastName", lastName, "company", company));
        Mentor tutor = waitingMentor(profile);
        setApproval(tutor, "APPROVED", null);
        return tutor;
    }

    private static Instant inDays(int days) {
        return NOW.plus(Duration.ofDays(days));
    }

    private JsonNode directory(Session as, String more) throws Exception {
        return body(doGet("/api/mentors/directory?keyword=" + company + more, as).andExpect(status().isOk()));
    }

    private JsonNode onlyCard(Session as, String more) throws Exception {
        JsonNode tutors = directory(as, more).get("tutors");
        assertEquals(1, tutors.size());
        return tutors.get(0);
    }

    private static void assertStarts(Instant expected, JsonNode time) {
        assertEquals(expected, OffsetDateTime.parse(time.get("startsAt").asText()).toInstant());
    }

    @Test
    void aCardsNextOpenTime_isTheFirstOneTheStudentCouldBook() throws Exception {
        Mentor tutor = tutor("Mia", "Open");
        long task = createTask(tutor.session());
        createSlot(tutor, inDays(-1), "ONLINE", 1);
        createBooking(studentWithProfile(), createSlot(tutor, inDays(1), "ONLINE", 1));
        createSlot(tutor, inDays(2), "ONLINE", 1);
        createBooking(student, createSlot(mentorWithProfile(), inDays(2), "ONLINE", 1));
        long cancelled = createSlot(tutor, inDays(3), "ONLINE", 1);
        doPost("/api/availability/slots/" + cancelled + "/cancel", tutor.session(), Map.of("reason", "Ill"))
                .andExpect(status().isOk());
        createSlot(tutor, inDays(5), "ONLINE", 1);
        createSlot(tutor, inDays(4), "ONLINE", 1);

        JsonNode card = onlyCard(student, "");
        assertEquals("Open", card.get("mentor").get("lastName").asText());
        assertEquals(task, card.get("mentor").get("tasks").get(0).get("taskId").asLong());
        assertStarts(inDays(4), card.get("nextOpen"));
        assertEquals(false, card.get("nextOpen").get("coursesOnly").asBoolean());
        assertStarts(inDays(2), onlyCard(studentWithProfile(), "").get("nextOpen"));
    }

    private void limitTo(Mentor tutor, long slotId, Long... courseIds) throws Exception {
        doPut("/api/availability/slots/" + slotId + "/topics", tutor.session(),
                Map.of("scope", "SESSION", "courseIds", List.of(courseIds))).andExpect(status().isOk());
    }

    private static List<String> numbers(JsonNode time) {
        return time.get("courses").findValuesAsText("number");
    }

    @Test
    void theNextOpenTime_followsTheChosenSubjectAndCourse_andSkipsCoursesNoLongerApproved() throws Exception {
        Session admin = admin();
        Mentor tutor = tutor("Mia", "Courses");
        long math = createSubject(admin, uniqueSubject());
        long history = createSubject(admin, uniqueSubject());
        long history9 = approvedCourse(admin, tutor, history, "9");
        long math101 = approvedCourse(admin, tutor, math, "101");
        long math151 = approvedCourse(admin, tutor, math, "151");
        long math200 = approvedCourse(admin, tutor, math, "200");
        limitTo(tutor, createSlot(tutor, inDays(1), "ONLINE", 3), math200);
        limitTo(tutor, createSlot(tutor, inDays(2), "ONLINE", 3), history9);
        limitTo(tutor, createSlot(tutor, inDays(2).plusSeconds(3600), "ONLINE", 3), history9, math200);
        limitTo(tutor, createSlot(tutor, inDays(3), "ONLINE", 3), math101, math200);
        createSlot(tutor, inDays(4), "ONLINE", 3);
        limitTo(tutor, createSlot(tutor, inDays(5), "ONLINE", 3), math151);
        doPost("/api/mentors/courses/" + math200 + "/drop", tutor.session(), Map.of()).andExpect(status().isOk());

        JsonNode anything = onlyCard(student, "").get("nextOpen");
        assertStarts(inDays(2), anything);
        assertTrue(anything.get("coursesOnly").asBoolean());
        assertEquals(List.of("9"), numbers(anything));
        JsonNode anyMath = onlyCard(student, "&subjectId=" + math).get("nextOpen");
        assertStarts(inDays(3), anyMath);
        assertEquals(List.of("101"), numbers(anyMath));
        assertStarts(inDays(4), onlyCard(student, "&subjectId=" + math + "&courseNumber=151").get("nextOpen"));
    }

    private long dropIn(Mentor tutor, long courseId, Instant startsAt, Instant endsAt) throws Exception {
        JsonNode slot = publishDropIns(tutor, courseId, LocalDate.now(CAMPUS).plusWeeks(20 + ++dropInsMade), "09:00", "09:30").get(0);
        moveTo(slot.get("slotId").asLong(), startsAt, endsAt);
        return slot.get("slotId").asLong();
    }

    private void moveTo(long slotId, Instant startsAt, Instant endsAt) {
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(startsAt), Timestamp.from(endsAt), slotId);
    }

    @Test
    void theNextDropIn_hasItsOwnPlace_followsTheCourse_andStaysUntilItEnds() throws Exception {
        Session admin = admin();
        Mentor tutor = tutor("Mia", "Dropin");
        long math = createSubject(admin, uniqueSubject());
        long math101 = approvedCourse(admin, tutor, math, "101");
        long math151 = approvedCourse(admin, tutor, math, "151");
        dropIn(tutor, math101, NOW.minusSeconds(7200), NOW.minusSeconds(3600));
        long underWay = dropIn(tutor, math101, NOW.minusSeconds(1800), NOW.plusSeconds(1800));
        dropIn(tutor, math151, inDays(2), inDays(2).plusSeconds(3600));
        long clashing = createSlot(mentorWithProfile(), NOW.plusSeconds(1200), "ONLINE", 1);
        createSlot(tutor, inDays(3), "ONLINE", 1);

        JsonNode card = onlyCard(student, "");
        assertStarts(inDays(3), card.get("nextOpen"));
        JsonNode dropIn = card.get("nextDropIn");
        assertEquals(underWay, dropIn.get("slotId").asLong());
        assertStarts(NOW.minusSeconds(1800), dropIn);
        assertEquals(NOW.plusSeconds(1800), OffsetDateTime.parse(dropIn.get("endsAt").asText()).toInstant());
        assertEquals("ONLINE", dropIn.get("mode").asText());
        assertEquals("https://meet.example.com/leo", dropIn.get("meetingLink").asText());
        assertEquals(List.of("101"), numbers(dropIn));
        assertStarts(inDays(2), onlyCard(student, "&subjectId=" + math + "&courseNumber=151").get("nextDropIn"));

        createBooking(student, clashing);
        assertStarts(inDays(2), onlyCard(student, "").get("nextDropIn"));
        doPost("/api/mentors/courses/" + math151 + "/drop", tutor.session(), Map.of()).andExpect(status().isOk());
        assertTrue(onlyCard(student, "").get("nextDropIn").isNull());
    }

    private List<String> lastNames(Session as, String more) throws Exception {
        return directory(as, more).get("tutors").findValuesAsText("lastName");
    }

    @Test
    void tutorsAreListedSoonestFirst_thenByName_andMoreIsSaidOnlyWhenThereAreMore() throws Exception {
        Session admin = admin();
        long math = createSubject(admin, uniqueSubject());
        tutor("Zoe", "Aarons");
        tutor("Amy", "aarons");
        createSlot(tutor("Mia", "InTwoDays"), inDays(2), "ONLINE", 1);
        Mentor dropInOnly = tutor("Mia", "Tomorrow");
        dropIn(dropInOnly, approvedCourse(admin, dropInOnly, math, "1"), inDays(1), inDays(1).plusSeconds(3600));
        createSlot(dropInOnly, inDays(9), "ONLINE", 1);
        Mentor laterToStart = tutor("Mia", "NowA");
        dropIn(laterToStart, approvedCourse(admin, laterToStart, math, "1"), NOW.minusSeconds(600), NOW.plusSeconds(3600));
        Mentor firstToStart = tutor("Mia", "NowB");
        dropIn(firstToStart, approvedCourse(admin, firstToStart, math, "1"), NOW.minusSeconds(1800), NOW.plusSeconds(3600));

        List<String> everyone = List.of("NowA", "NowB", "Tomorrow", "InTwoDays", "aarons", "Aarons");
        assertEquals(everyone, lastNames(student, ""));
        for (int size = 1; size <= 6; size++) {
            JsonNode page = directory(student, "&size=" + size);
            assertEquals(everyone.subList(0, size), page.get("tutors").findValuesAsText("lastName"));
            assertEquals(size < 6, page.get("more").asBoolean());
        }
    }

    @Test
    void twentyTutorsComeBack_unlessAnotherSizeIsAskedFor() throws Exception {
        for (int i = 0; i < 21; i++) {
            tutor("Mia", "Many");
        }

        List<Long> sameNames = directory(student, "&size=21").findValues("mentorId").stream()
                .map(JsonNode::asLong).distinct().toList();
        assertEquals(sameNames.stream().sorted().toList(), sameNames);
        assertEquals(20, directory(student, "").get("tutors").size());
        assertTrue(directory(student, "").get("more").asBoolean());
        assertEquals(21, directory(student, "&size=500").get("tutors").size());
        for (int size : new int[]{0, -1, 501}) {
            doGet("/api/mentors/directory?size=" + size, student).andExpect(status().isBadRequest());
        }
    }

    @Test
    void onlyApprovedTutorsWhoFitTheChoiceAreListed_andNeverTheStudentThemself() throws Exception {
        Session admin = admin();
        Mentor self = approvedStudentTutor();
        jdbc.update("UPDATE mentors SET company = ?, last_name = 'Able' WHERE mentor_id = ?", company, self.mentorId());
        setApproval(tutor("Mia", "Waiting"), "WAITING", null);
        long math = createSubject(admin, uniqueSubject());
        approvedCourse(admin, tutor("Mia", "Math"), math, "151");
        approvedCourse(admin, tutor("Mia", "History"), createSubject(admin, uniqueSubject()), "9");

        assertEquals(List.of("Able", "History", "Math"), lastNames(student, ""));
        assertEquals(List.of("History", "Math"), lastNames(self.session(), ""));
        assertEquals(List.of("History"), lastNames(self.session(), "&size=1"));
        assertEquals(List.of("Math"), lastNames(student, "&subjectId=" + math));
        assertEquals(List.of("Math"), lastNames(student, "&subjectId=" + math + "&courseNumber=1-51"));
        assertEquals(List.of(), lastNames(student, "&subjectId=" + math + "&courseNumber=152"));
        doGet("/api/mentors/directory?courseNumber=151", student).andExpect(status().isBadRequest());
    }

    @Test
    void onlyStudentsSeeTheDirectory_andItNeverGivesABookableSessionsLinkOrACheckInCode() throws Exception {
        Session admin = admin();
        Mentor tutor = tutor("Mia", "Secrets");
        createSlot(tutor, inDays(1), "ONLINE", 1);
        dropIn(tutor, approvedCourse(admin, tutor, createSubject(admin, uniqueSubject()), "1"), inDays(2),
                inDays(2).plusSeconds(3600));

        doGet("/api/mentors/directory", null).andExpect(status().isUnauthorized());
        doGet("/api/mentors/directory", tutor.session()).andExpect(status().isForbidden());
        String reply = directory(student, "").toString();
        assertFalse(reply.contains("https://meet.example.com/abc"), reply);
        assertFalse(reply.contains("checkInCode"), reply);
        String search = doGet("/api/mentors/search?keyword=" + company, null).andReturn().getResponse().getContentAsString();
        assertFalse(search.contains("startsAt"), search);
    }
}
