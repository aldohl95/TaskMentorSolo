package com.taskmentor.taskmentor.api;

import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.time.Duration;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Regression: the request validation allowed up to 2000 characters, but Hibernate had created the
 * columns as VARCHAR(255), so a 300-character bio passed validation and then failed in the database.
 * Every text field is sent at exactly its maximum allowed length, so the database must be at least as
 * wide as the validation. If someone raises a {@code @Size} without a migration, this test fails.
 */
class FieldLengthApiTest extends IntegrationTest {

    private static String chars(int n) {
        return "x".repeat(n);
    }

    @Test
    void studentProfile_acceptsEveryFieldAtItsMaximumLength() throws Exception {
        Map<String, Object> profile = new HashMap<>();
        profile.put("firstName", chars(100));
        profile.put("lastName", chars(100));
        profile.put("bio", chars(2000));
        profile.put("major", chars(100));
        profile.put("gradYear", 2100);
        profile.put("interests", chars(1000));

        doPut("/api/students/profile", register("STUDENT"), profile).andExpect(status().isCreated());
    }

    @Test
    void mentorProfile_acceptsEveryFieldAtItsMaximumLength() throws Exception {
        Map<String, Object> profile = new HashMap<>();
        profile.put("firstName", chars(100));
        profile.put("lastName", chars(100));
        profile.put("bio", chars(2000));
        profile.put("standing", "PROFESSIONAL");
        profile.put("roleTitle", chars(100));
        profile.put("company", chars(100));
        profile.put("yrsExp", chars(50));
        profile.put("industries", chars(1000));
        profile.put("expertise", chars(1000));
        profile.put("photoUrl", chars(500));

        doPut("/api/mentors/profile", register("MENTOR"), profile).andExpect(status().isCreated());
    }

    @Test
    void standingFields_acceptTheirMaximumLength() throws Exception {
        waitingMentor(Map.of("firstName", "Pat", "lastName", "Peer", "standing", "STUDENT",
                "major", chars(100), "gradYear", 2100));
        waitingMentor(Map.of("firstName", "Lee", "lastName", "Professor", "standing", "PROFESSOR",
                "department", chars(100)));
    }

    @Test
    void task_acceptsTheMaximumTitleDescriptionAndDuration() throws Exception {
        Mentor mentor = mentorWithProfile();

        doPost("/api/tasks", mentor.session(), Map.of(
                "title", chars(200), "description", chars(2000), "duration", 180, "category", "CAREER_ADVICE"))
                .andExpect(status().isCreated());
    }

    @Test
    void booking_acceptsTheMaximumStudentMessage() throws Exception {
        long slotId = createSlot(mentorWithProfile(), Duration.ofDays(7), "IN_PERSON", 2);

        doPost("/api/bookings", studentWithProfile(), Map.of("slotId", slotId, "studentMsg", chars(1000)))
                .andExpect(status().isCreated());
        doPost("/api/bookings", studentWithProfile(), Map.of("slotId", slotId, "studentMsg", chars(1001)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.studentMsg").exists());
    }
}
