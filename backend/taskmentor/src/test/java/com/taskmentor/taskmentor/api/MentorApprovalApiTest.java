package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MentorApprovalApiTest extends IntegrationTest {

    private static final Map<String, Object> PEER = Map.of("firstName", "Pat", "lastName", "Peer",
            "standing", "STUDENT", "major", "Mathematics", "gradYear", 2027);
    private static final Map<String, Object> PROFESSOR = Map.of("firstName", "Lee", "lastName", "Professor",
            "standing", "PROFESSOR", "department", "History");
    private static final String REASON = "Please add your department";

    private static Map<String, Object> with(Map<String, Object> profile, String field, Object value) {
        Map<String, Object> changed = new HashMap<>(profile);
        changed.put(field, value);
        return changed;
    }

    private ResultActions save(Mentor mentor, Map<String, Object> profile) throws Exception {
        return doPut("/api/mentors/profile", mentor.session(), profile);
    }

    private ResultActions ownProfile(Mentor mentor) throws Exception {
        return doGet("/api/mentors/profile", mentor.session()).andExpect(status().isOk());
    }

    private ResultActions addTask(Mentor mentor) throws Exception {
        return doPost("/api/tasks", mentor.session(), Map.of("title", "Review", "description", "Together",
                "duration", 30, "category", "RESUME_REVIEW"));
    }

    private ResultActions publishHours(Mentor mentor) throws Exception {
        LocalDate day = LocalDate.now().plusDays(7);
        return doPost("/api/availability", mentor.session(), Map.of("dayOfWeek", day.getDayOfWeek().name(),
                "startTime", "10:00", "endTime", "10:30", "startDate", day.toString(), "endDate", day.toString(),
                "slotMinutes", 30, "capacity", 1, "mode", "ONLINE", "meetingLink", "https://meet.example.com/abc"));
    }

    @ParameterizedTest
    @CsvSource({
            "STUDENT, major, Major is required",
            "STUDENT, gradYear, Graduation year is required",
            "PROFESSOR, department, Department is required",
            "PROFESSIONAL, roleTitle, Role title is required",
            "PROFESSIONAL, company, Company is required"})
    void eachStanding_requiresItsOwnFields(String standing, String field, String message) throws Exception {
        doPut("/api/mentors/profile", register("MENTOR"),
                Map.of("firstName", "Mia", "lastName", "Mentor", "standing", standing))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors." + field).value(message));
    }

    @Test
    void aProfileWithoutAStanding_isRejected() throws Exception {
        doPut("/api/mentors/profile", register("MENTOR"), Map.of("firstName", "Mia", "lastName", "Mentor"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.standing").value("Choose your standing"));
    }

    @Test
    void changingStanding_clearsTheFieldsOfTheOldOne() throws Exception {
        Mentor mentor = waitingMentor(PROFESSIONAL);

        save(mentor, with(PROFESSOR, "company", "Acme"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.standing").value("PROFESSOR"))
                .andExpect(jsonPath("$.department").value("History"))
                .andExpect(jsonPath("$.company").isEmpty())
                .andExpect(jsonPath("$.roleTitle").isEmpty());
    }

    @Test
    void aFirstSavedProfile_isWaitingForApproval() throws Exception {
        ownProfile(waitingMentor(PEER))
                .andExpect(jsonPath("$.approvalStatus").value("WAITING"))
                .andExpect(jsonPath("$.refusalReason").isEmpty());
    }

    @ParameterizedTest
    @CsvSource(value = {"WAITING, NULL", "REFUSED, Please add your department"}, nullValues = "NULL")
    void untilApproved_aMentorIsHiddenAndCannotAddTasksOrHours(String approvalStatus, String reason) throws Exception {
        String unique = "x" + UUID.randomUUID().toString().replace("-", "");
        Mentor mentor = waitingMentor(with(with(with(PROFESSIONAL, "lastName", unique), "industries", unique),
                "expertise", unique));
        setApproval(mentor, approvalStatus, reason);

        for (String search : new String[]{"", "?keyword=" + unique, "?industry=" + unique, "?expertise=" + unique}) {
            doGet("/api/mentors/search" + search, null)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.mentorId == " + mentor.mentorId() + ")]").isEmpty());
        }
        doGet("/api/mentors/" + mentor.mentorId() + "/profile", null).andExpect(status().isNotFound());
        doGet("/api/mentors/" + mentor.mentorId() + "/slots", studentWithProfile()).andExpect(status().isNotFound());
        addTask(mentor).andExpect(status().isConflict()).andExpect(jsonPath("$.detail", containsString("approved")));
        publishHours(mentor).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("approved")));
    }

    @Test
    void onceApproved_aMentorIsFoundAndCanAddTasksAndHours() throws Exception {
        String unique = "x" + UUID.randomUUID().toString().replace("-", "");
        Mentor mentor = waitingMentor(with(PEER, "major", unique));
        setApproval(mentor, "APPROVED", null);

        addTask(mentor).andExpect(status().isCreated());
        publishHours(mentor).andExpect(status().isCreated());
        doGet("/api/mentors/search?keyword=" + unique, null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].standing").value("STUDENT"))
                .andExpect(jsonPath("$[0].gradYear").value(2027));
    }

    @Test
    void searchingByDepartment_findsAProfessor() throws Exception {
        String unique = "x" + UUID.randomUUID().toString().replace("-", "");
        Mentor mentor = waitingMentor(with(PROFESSOR, "department", unique));
        setApproval(mentor, "APPROVED", null);

        doGet("/api/mentors/search?keyword=" + unique, null).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void anApprovedMentor_cannotChangeTheirOwnStanding() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        setApproval(mentor, "APPROVED", null);

        save(mentor, PROFESSOR).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ask an admin to change your standing"));

        ownProfile(mentor).andExpect(jsonPath("$.standing").value("STUDENT"));
    }

    @Test
    void savingARefusedProfile_sendsItBackForApproval() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        setApproval(mentor, "REFUSED", REASON);
        ownProfile(mentor).andExpect(jsonPath("$.refusalReason").value(REASON));

        save(mentor, with(PROFESSOR, "refusalReasonSeen", REASON)).andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalStatus").value("WAITING"))
                .andExpect(jsonPath("$.refusalReason").isEmpty());
    }

    @Test
    void aRefusalTheMentorHasNotSeen_isNotWipedByASave() throws Exception {
        Mentor mentor = waitingMentor(PEER);
        setApproval(mentor, "REFUSED", REASON);

        save(mentor, with(PEER, "bio", "Edited")).andExpect(status().isConflict());
        save(mentor, with(PEER, "refusalReasonSeen", "An earlier reason")).andExpect(status().isConflict());

        ownProfile(mentor).andExpect(jsonPath("$.approvalStatus").value("REFUSED"))
                .andExpect(jsonPath("$.refusalReason").value(REASON));
    }

    @Test
    void approvalDetails_neverAppearToOthers() throws Exception {
        Mentor mentor = mentorWithProfile();
        Session student = studentWithProfile();
        createBooking(student, createSlot(mentor, Duration.ofDays(7), "ONLINE", 1));

        doGet("/api/mentors/" + mentor.mentorId() + "/profile", null)
                .andExpect(jsonPath("$.approvalStatus").doesNotExist())
                .andExpect(jsonPath("$.refusalReason").doesNotExist());
        doGet("/api/mentors/search", null)
                .andExpect(jsonPath("$[*].approvalStatus").isEmpty())
                .andExpect(jsonPath("$[*].refusalReason").isEmpty());
        doGet("/api/bookings/student", student)
                .andExpect(jsonPath("$[0].mentor.standing").value("PROFESSIONAL"))
                .andExpect(jsonPath("$[0].mentor.approvalStatus").doesNotExist())
                .andExpect(jsonPath("$[0].mentor.refusalReason").doesNotExist());
    }
}
