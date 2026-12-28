package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProfileApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void saveStudentProfile_returns201FirstTimeThen200AndUpdatesInPlace() throws Exception {
        Session student = register("STUDENT");

        doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student", "major", "CS"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.firstName").value("Sam"));

        doPut("/api/students/profile", student, Map.of("firstName", "Samuel", "lastName", "Student"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Samuel"));
    }

    @Test
    void aCollegeIdFromAnOldOpenPage_isIgnored() throws Exception {
        Session student = register("STUDENT");

        doPut("/api/students/profile", student, Map.of("firstName", "Sam", "lastName", "Student", "collegeId", "012345678"))
                .andExpect(status().isCreated());

        doGet("/api/students/profile", student).andExpect(jsonPath("$.firstName").value("Sam"))
                .andExpect(jsonPath("$.collegeId").doesNotExist());
    }

    @Test
    void getOwnProfile_beforeSavingOne_returns404() throws Exception {
        doGet("/api/students/profile", register("STUDENT")).andExpect(status().isNotFound());
        doGet("/api/mentors/profile", register("MENTOR")).andExpect(status().isNotFound());
    }

    @Test
    void listBookings_beforeSavingAProfile_returnsAnEmptyList() throws Exception {
        doGet("/api/bookings/student", register("STUDENT")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        doGet("/api/bookings/mentor", register("MENTOR")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void saveProfile_withMissingRequiredFields_returns400WithFieldErrors() throws Exception {
        doPut("/api/students/profile", register("STUDENT"), Map.of("bio", "no names"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.firstName").value("First name is required"))
                .andExpect(jsonPath("$.errors.lastName").value("Last name is required"));
    }

    @Test
    void saveProfile_withOverlongText_returns400() throws Exception {
        doPut("/api/students/profile", register("STUDENT"),
                Map.of("firstName", "Sam", "lastName", "Student", "bio", "x".repeat(2001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bio").exists());
    }

    // ---- role enforcement: the role is no longer cosmetic -----------------------------------

    @Test
    void aMentorCannotSaveAStudentProfile() throws Exception {
        doPut("/api/students/profile", register("MENTOR"), Map.of("firstName", "Mia", "lastName", "Mentor"))
                .andExpect(status().isForbidden());
    }

    // ---- visibility ---------------------------------------------------------------------------

    @Test
    void anyoneCanSeeWhereToWriteForHelp() throws Exception {
        doGet("/api/help", null).andExpect(status().isOk()).andExpect(jsonPath("$.supportEmail").value("help@college.edu"));
    }

    @Test
    void aTutorsPage_needsALogin_andSoDoTheTutoredSubjects() throws Exception {
        Mentor mentor = mentorWithProfile();

        Session student = studentWithProfile();

        for (String url : List.of("/api/mentors/" + mentor.mentorId() + "/profile", "/api/subjects/tutored")) {
            doGet(url, null).andExpect(status().isUnauthorized());
            doGet(url, student).andExpect(status().isOk());
        }
    }

    @Test
    void studentProfiles_arePrivate_visibleOnlyToTheOwnerAndBookedMentors() throws Exception {
        Session owner = studentWithProfile();
        long studentId = body(doGet("/api/students/profile", owner)).get("studentId").asLong();
        String url = "/api/students/" + studentId + "/profile";

        Mentor bookedMentor = mentorWithProfile();
        createBooking(owner, createSlot(bookedMentor, Duration.ofDays(7), "IN_PERSON", 1));

        doGet(url, owner).andExpect(status().isOk());
        doGet(url, bookedMentor.session()).andExpect(status().isOk());

        // Anyone else gets a 404, so the profile's existence is not revealed.
        doGet(url, studentWithProfile()).andExpect(status().isNotFound());
        doGet(url, mentorWithProfile().session()).andExpect(status().isNotFound());
        doGet(url, null).andExpect(status().isUnauthorized());
    }

    @Test
    void mentors_keepProfileAccessForPastSessions_butLoseItWhenTheBookingIsCancelled() throws Exception {
        Session student = studentWithProfile();
        String url = "/api/students/" + body(doGet("/api/students/profile", student)).get("studentId").asLong()
                + "/profile";

        Mentor taught = mentorWithProfile();
        long pastSlot = createSlot(taught, Duration.ofDays(7), "IN_PERSON", 1);
        createBooking(student, pastSlot);
        Instant lastWeek = Instant.now().minus(Duration.ofDays(7));
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?",
                Timestamp.from(lastWeek), Timestamp.from(lastWeek.plus(Duration.ofMinutes(30))), pastSlot);
        doGet(url, taught.session()).andExpect(status().isOk());

        Mentor droppedByStudent = mentorWithProfile();
        long dropped = createBooking(student, createSlot(droppedByStudent, Duration.ofDays(8), "IN_PERSON", 1));
        doPost("/api/bookings/" + dropped + "/cancel", student, Map.of()).andExpect(status().isOk());
        doGet(url, droppedByStudent.session()).andExpect(status().isNotFound());

        Mentor cancelledSession = mentorWithProfile();
        long slotId = createSlot(cancelledSession, Duration.ofDays(9), "IN_PERSON", 1);
        createBooking(student, slotId);
        doPost("/api/availability/slots/" + slotId + "/cancel", cancelledSession.session(),
                Map.of("reason", "I am ill")).andExpect(status().isOk());
        doGet(url, cancelledSession.session()).andExpect(status().isNotFound());
    }
}
