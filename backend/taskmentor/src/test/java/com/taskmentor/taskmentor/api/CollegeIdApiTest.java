package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class CollegeIdApiTest extends IntegrationTest {

    private static Map<String, Object> profileWith(String collegeId) {
        Map<String, Object> profile = new HashMap<>(Map.of("firstName", "Ana", "lastName", "Lopez"));
        profile.put("collegeId", collegeId);
        return profile;
    }

    @Test
    void aStudentSavesTheirCollegeId_andSeesIt_leadingZerosAndAll() throws Exception {
        Session ana = studentWithProfile();
        String id = "0" + uniqueCollegeId().substring(1);

        doPut("/api/students/profile", ana, profileWith(id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeId").value(id));

        doGet("/api/students/profile", ana).andExpect(jsonPath("$.collegeId").value(id));
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678", "1234567890", "12345678a", "123 45678"})
    void aCollegeId_isExactlyNineDigits(String typed) throws Exception {
        doPut("/api/students/profile", studentWithProfile(), profileWith(typed)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.collegeId").value("College ID must be exactly 9 digits"));
    }

    @Test
    void twoStudents_cannotHaveTheSameCollegeId() throws Exception {
        String id = uniqueCollegeId();
        doPut("/api/students/profile", studentWithProfile(), profileWith(id)).andExpect(status().isOk());

        doPut("/api/students/profile", studentWithProfile(), profileWith(id)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Another student already has that college ID"));
    }

    @Test
    void bookingTutoring_needsACollegeId_butOtherTopicsDoNot() throws Exception {
        Session admin = admin();
        Mentor maya = mentorWithProfile();
        long tutoring = tutoringTask(approvedCourse(admin, maya, createSubject(admin, uniqueSubject()), "151"));
        long review = createTask(maya.session());
        Session ana = studentWithoutCollegeId();

        doPost("/api/bookings", ana, Map.of("slotId", createSlot(maya, Duration.ofDays(7), "ONLINE", 3), "taskId", tutoring))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Add your college ID to your profile before booking tutoring"));
        createBooking(ana, createSlot(maya, Duration.ofDays(8), "ONLINE", 3), review);

        doPut("/api/students/profile", ana, profileWith(uniqueCollegeId())).andExpect(status().isOk());
        createBooking(ana, createSlot(maya, Duration.ofDays(9), "ONLINE", 3), tutoring);
    }

    @Test
    void aCollegeId_neverReachesOtherPeople() throws Exception {
        Mentor maya = mentorWithProfile();
        Session ana = studentWithProfile();
        String id = uniqueCollegeId();
        doPut("/api/students/profile", ana, profileWith(id)).andExpect(status().isOk());
        long bookingId = createBooking(ana, createSlot(maya, Duration.ofDays(7), "ONLINE", 3));
        long studentId = body(doGet("/api/bookings/" + bookingId, ana)).get("student").get("studentId").asLong();

        for (String url : List.of("/api/bookings/mentor", "/api/bookings/" + bookingId,
                "/api/students/" + studentId + "/profile")) {
            doGet(url, maya.session()).andExpect(status().isOk()).andExpect(content().string(not(containsString(id))));
        }
    }

    @Test
    void aStudentWithNoCollegeId_canSaveTheirProfile_andCanClearAnIdNotYetConfirmed() throws Exception {
        Session ana = studentWithProfile();

        doPut("/api/students/profile", ana, profileWith("")).andExpect(status().isOk())
                .andExpect(jsonPath("$.collegeId").isEmpty());
        doPut("/api/students/profile", studentWithoutCollegeId(), profileWith("")).andExpect(status().isOk());
    }

    @Test
    void aTakenCollegeId_isNeverWrittenToTheLogs(CapturedOutput output) throws Exception {
        String id = uniqueCollegeId();
        doPut("/api/students/profile", studentWithProfile(), profileWith(id)).andExpect(status().isOk());

        doPut("/api/students/profile", studentWithProfile(), profileWith(id)).andExpect(status().isConflict());

        org.junit.jupiter.api.Assertions.assertFalse(output.getAll().contains(id), "the college ID reached the logs");
    }
}
