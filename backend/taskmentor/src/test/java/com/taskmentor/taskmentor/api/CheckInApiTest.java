package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CheckInApiTest extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    private Session admin;
    private Mentor maya;
    private long math151;

    @BeforeEach
    void fixtures() throws Exception {
        admin = admin();
        maya = mentorWithProfile();
        math151 = approvedCourse(admin, maya, createSubject(admin, uniqueSubject()), "151");
    }

    private record DropIn(long slotId, String code) {
    }

    private DropIn dropInStartingIn(Mentor mentor, long courseId, Duration untilStart) throws Exception {
        JsonNode slot = publishDropIns(mentor, courseId, LocalDate.now(CAMPUS).plusWeeks(3), "09:00", "09:30").get(0);
        Instant start = Instant.now().plus(untilStart);
        jdbc.update("UPDATE slots SET starts_at = ?, ends_at = ? WHERE slot_id = ?", Timestamp.from(start),
                Timestamp.from(start.plus(Duration.ofMinutes(30))), slot.get("slotId").asLong());
        return new DropIn(slot.get("slotId").asLong(), slot.get("checkInCode").asText());
    }

    private ResultActions checkIn(Session as, String code) throws Exception {
        return doPost("/api/check-ins", as, Map.of("code", code));
    }

    @Test
    void eachDropIn_getsItsOwnCode_thatOnlyItsTutorSees() throws Exception {
        JsonNode slots = publishDropIns(maya, math151, LocalDate.now(CAMPUS).plusWeeks(3), "14:00", "16:00");
        createSlot(maya, Duration.ofDays(40), "ONLINE", 3);

        Set<String> codes = new HashSet<>();
        for (JsonNode slot : slots) {
            codes.add(slot.get("checkInCode").asText());
        }
        assertEquals(4, codes.size());
        codes.forEach(code -> org.junit.jupiter.api.Assertions.assertTrue(code.matches("[A-HJ-NP-Z2-9]{8}"), code));
        for (JsonNode slot : body(doGet("/api/availability/slots", maya.session()))) {
            assertEquals(slot.get("dropIn").asBoolean(), !slot.get("checkInCode").isNull());
        }
    }

    @Test
    void aStudentChecksInOnce_andCheckingInAgainChangesNothing() throws Exception {
        DropIn dropIn = dropInStartingIn(maya, math151, Duration.ofMinutes(10));
        Session ana = studentWithProfile();

        long first = body(checkIn(ana, dropIn.code()).andExpect(status().isOk())
                .andExpect(jsonPath("$.slotId").value(dropIn.slotId()))
                .andExpect(jsonPath("$.status").value("CONFIRMED"))).get("attendanceId").asLong();

        checkIn(ana, dropIn.code().toLowerCase()).andExpect(status().isOk())
                .andExpect(jsonPath("$.attendanceId").value(first));
    }

    @ParameterizedTest
    @CsvSource({"16, 409", "14, 200", "-44, 200", "-46, 409"})
    void checkIn_opens15MinutesBefore_andCloses15MinutesAfterTheEnd(int minutesUntilStart, int expected) throws Exception {
        DropIn dropIn = dropInStartingIn(maya, math151, Duration.ofMinutes(minutesUntilStart));

        assertEquals(expected, checkIn(studentWithProfile(), dropIn.code()).andReturn().getResponse().getStatus());
    }

    @Test
    void aWrongCode_alwaysGetsTheSameAnswer_andACancelledSessionTakesNone() throws Exception {
        DropIn dropIn = dropInStartingIn(maya, math151, Duration.ofMinutes(10));
        Session ana = studentWithProfile();

        for (String code : List.of("ZZZZZZZZ", dropIn.code().substring(0, 7) + "X", "")) {
            checkIn(ana, code).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("No drop-in session has that code"));
        }
        jdbc.update("UPDATE slots SET status = 'CANCELLED' WHERE slot_id = ?", dropIn.slotId());
        checkIn(ana, dropIn.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session was cancelled"));
    }

    @Test
    void onlySignedInStudentsWithACollegeId_canCheckIn() throws Exception {
        DropIn dropIn = dropInStartingIn(maya, math151, Duration.ofMinutes(10));

        checkIn(null, dropIn.code()).andExpect(status().isUnauthorized());
        checkIn(mentorWithProfile().session(), dropIn.code()).andExpect(status().isForbidden());
        checkIn(studentWithoutCollegeId(), dropIn.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Add your college ID to your profile before checking in"));
    }

    @Test
    void aStudentTutor_cannotCheckInToTheirOwnSession_orWhileTeachingOrBookedElsewhere() throws Exception {
        Mentor leo = approvedStudentTutor();
        long leos151 = approvedCourse(admin, leo, createSubject(admin, uniqueSubject()), "151");
        DropIn own = dropInStartingIn(leo, leos151, Duration.ofMinutes(10));
        DropIn mayas = dropInStartingIn(maya, math151, Duration.ofMinutes(10));

        checkIn(leo.session(), own.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You can't check in to your own session"));
        checkIn(leo.session(), mayas.code()).andExpect(status().isConflict());

        Session ana = studentWithProfile();
        createBooking(ana, createSlot(mentorWithProfile(), Instant.now().plus(Duration.ofMinutes(20)), "ONLINE", 1));
        checkIn(ana, mayas.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You already have a booking at that time"));
    }

    @Test
    void aCollegeId_isFixedOnceItIsOnConfirmedAttendance() throws Exception {
        Session ana = studentWithProfile();
        String original = body(doGet("/api/students/profile", ana)).get("collegeId").asText();
        Map<String, Object> changed = new HashMap<>(Map.of("firstName", "Ana", "lastName", "Lopez", "collegeId", uniqueCollegeId()));
        doPut("/api/students/profile", ana, changed).andExpect(status().isOk());
        String current = (String) changed.get("collegeId");

        checkIn(ana, dropInStartingIn(maya, math151, Duration.ofMinutes(10)).code()).andExpect(status().isOk());

        changed.put("collegeId", uniqueCollegeId());
        doPut("/api/students/profile", ana, changed).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Your college ID is on confirmed hours. Ask an admin to change it"));
        changed.put("collegeId", null);
        doPut("/api/students/profile", ana, changed).andExpect(status().isConflict());
        changed.put("collegeId", current);
        doPut("/api/students/profile", ana, changed).andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertNotEquals(original, current);
    }

    @Test
    void aPausedDropIn_orOneWhoseMentorWasRemoved_takesNoCheckIns() throws Exception {
        DropIn paused = dropInStartingIn(maya, math151, Duration.ofMinutes(10));
        doPost("/api/admin/courses/" + math151 + "/withdraw", admin, Map.of("reason", "Complaints")).andExpect(status().isOk());

        checkIn(studentWithProfile(), paused.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This session has no courses listed, so it isn't taking check-ins"));

        Mentor leo = mentorWithProfile();
        long leos151 = approvedCourse(admin, leo, createSubject(admin, uniqueSubject()), "151");
        DropIn underWay = dropInStartingIn(leo, leos151, Duration.ofMinutes(-5));
        doPost("/api/admin/mentors/" + leo.mentorId() + "/remove", admin, Map.of("reason", "Complaints"))
                .andExpect(status().isOk());
        checkIn(studentWithProfile(), underWay.code()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This mentor is no longer available"));
    }

    @Test
    void theTutorStillSeesTheCode_untilCheckInCloses() throws Exception {
        DropIn justEnded = dropInStartingIn(maya, math151, Duration.ofMinutes(-40));
        Mentor sam = mentorWithProfile();
        createSlot(sam, Instant.now().minus(Duration.ofMinutes(40)), "ONLINE", 3);

        JsonNode slots = body(doGet("/api/availability/slots", maya.session()));
        assertEquals(List.of(justEnded.code()), slots.findValuesAsText("checkInCode"));
        doGet("/api/availability/slots", sam.session()).andExpect(jsonPath("$").isEmpty());
    }
}
