package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DropInApiTest extends IntegrationTest {

    private Mentor maya;
    private long math151;
    private LocalDate day;

    @BeforeEach
    void fixtures() throws Exception {
        Session admin = admin();
        maya = mentorWithProfile();
        math151 = approvedCourse(admin, maya, createSubject(admin, uniqueSubject()), "151");
        day = LocalDate.now(CAMPUS).plusWeeks(1);
    }

    private Map<String, Object> dropIn(List<Long> courseIds) {
        Map<String, Object> hours = new HashMap<>(oneDayOfHours(day, "14:00", "15:00"));
        hours.remove("capacity");
        hours.put("dropIn", true);
        hours.put("courseIds", courseIds);
        return hours;
    }

    @Test
    void aDropIn_listsItsCourses_andAsksForNoSeatLimit() throws Exception {
        JsonNode slots = body(doPost("/api/availability", maya.session(), dropIn(List.of(math151)))
                .andExpect(status().isCreated())).get("slots");

        for (JsonNode slot : slots) {
            org.junit.jupiter.api.Assertions.assertTrue(slot.get("dropIn").asBoolean());
            org.junit.jupiter.api.Assertions.assertEquals(List.of("151"), slot.get("courses").findValuesAsText("number"));
        }
        doPost("/api/availability", maya.session(), dropIn(null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Drop-in sessions must list the courses they cover"));
        Map<String, Object> noSeats = new HashMap<>(oneDayOfHours(day.plusDays(1), "14:00", "15:00"));
        noSeats.remove("capacity");
        doPost("/api/availability", maya.session(), noSeats).andExpect(status().isBadRequest());
    }

    @Test
    void aDropIn_isNeverOfferedOrBooked() throws Exception {
        long slotId = body(doPost("/api/availability", maya.session(), dropIn(List.of(math151))))
                .get("slots").get(0).get("slotId").asLong();
        Session ana = studentWithProfile();

        doGet("/api/mentors/" + maya.mentorId() + "/slots", ana).andExpect(jsonPath("$").isEmpty());
        doPost("/api/bookings", ana, Map.of("slotId", slotId, "taskId", tutoringTask(math151)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Drop-in sessions don't take bookings. Turn up and check in"));
    }

    @Test
    void aDropIn_mustKeepListingCourses_whenItsCoursesChange() throws Exception {
        long slotId = body(doPost("/api/availability", maya.session(), dropIn(List.of(math151))))
                .get("slots").get(0).get("slotId").asLong();

        doPut("/api/availability/slots/" + slotId + "/topics", maya.session(), Map.of("scope", "SESSION"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Drop-in sessions must list the courses they cover"));
        doGet("/api/availability/slots", maya.session()).andExpect(jsonPath("$[0].coursesOnly").value(true));
        doPost("/api/availability/slots/" + slotId + "/cancel", maya.session(), Map.of("reason", "Exam week"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void aDropIn_obeysTheOverlapRules() throws Exception {
        doPost("/api/availability", maya.session(), dropIn(List.of(math151))).andExpect(status().isCreated());
        doPost("/api/availability", maya.session(), dropIn(List.of(math151))).andExpect(status().isConflict());

        Session admin = admin();
        Mentor leo = approvedStudentTutor();
        long leos151 = approvedCourse(admin, leo, createSubject(admin, uniqueSubject()), "151");
        Map<String, Object> leosDropIn = dropIn(List.of(leos151));
        doPost("/api/availability", leo.session(), leosDropIn).andExpect(status().isCreated());
        long elsewhere = createSlot(mentorWithProfile(), day.atTime(14, 0).atZone(CAMPUS).toInstant(), "ONLINE", 1);
        doPost("/api/bookings", leo.session(), Map.of("slotId", elsewhere)).andExpect(status().isConflict());
    }

    @Test
    void aMissingSeatLimit_isAFieldError_likeTheOtherFields() throws Exception {
        Map<String, Object> noSeats = new HashMap<>(oneDayOfHours(day, "14:00", "15:00"));
        noSeats.remove("capacity");

        doPost("/api/availability", maya.session(), noSeats).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capacity").value("Capacity is required"));
    }
}
