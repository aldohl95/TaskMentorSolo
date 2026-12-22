package com.taskmentor.taskmentor.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.taskmentor.taskmentor.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AvailabilityApiTest extends IntegrationTest {

    private static final LocalDate FIRST_DAY = LocalDate.now(ZoneId.of("America/Los_Angeles")).plusWeeks(1);

    @Autowired
    private JdbcTemplate jdbc;

    private static Map<String, Object> weekly(Map<String, Object> changes) {
        Map<String, Object> rule = new HashMap<>(Map.of(
                "dayOfWeek", FIRST_DAY.getDayOfWeek().name(), "startTime", "14:00", "endTime", "16:00",
                "startDate", FIRST_DAY.toString(), "endDate", FIRST_DAY.plusWeeks(1).toString(),
                "slotMinutes", 30, "capacity", 3, "mode", "IN_PERSON",
                "building", "Baker Hall", "room", "204"));
        rule.putAll(changes);
        return rule;
    }

    private int slotRows(Mentor mentor) {
        return jdbc.queryForObject("SELECT count(*) FROM slots WHERE mentor_id = ?", Integer.class, mentor.mentorId());
    }

    @Test
    void publish_createsEverySlotInCampusTime() throws Exception {
        Mentor mentor = mentorWithProfile();

        doPost("/api/availability", mentor.session(), weekly(Map.of()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ruleId").isNumber())
                .andExpect(jsonPath("$.slots.length()").value(8));

        doGet("/api/availability/slots", mentor.session())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(8))
                .andExpect(jsonPath("$[0].startsAt", startsWith(FIRST_DAY + "T14:00:00-0")))
                .andExpect(jsonPath("$[0].endsAt", startsWith(FIRST_DAY + "T14:30:00-0")))
                .andExpect(jsonPath("$[0].capacity").value(3))
                .andExpect(jsonPath("$[0].bookedCount").value(0))
                .andExpect(jsonPath("$[0].status").value("OPEN"))
                .andExpect(jsonPath("$[0].building").value("Baker Hall"))
                .andExpect(jsonPath("$[0].room").value("204"))
                .andExpect(jsonPath("$[0].weeklyHours.from").value("14:00"))
                .andExpect(jsonPath("$[0].weeklyHours.to").value("16:00"))
                .andExpect(jsonPath("$[0].weeklyHours.sessionMinutes").value(30));
    }

    @Test
    void overlappingTimes_return409_andSaveNothing() throws Exception {
        Mentor mentor = mentorWithProfile();
        doPost("/api/availability", mentor.session(), weekly(Map.of())).andExpect(status().isCreated());

        doPost("/api/availability", mentor.session(), weekly(Map.of("startTime", "15:45", "endTime", "16:45")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("These times overlap slots you already published"));

        assertEquals(8, slotRows(mentor));
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM availability_rules WHERE mentor_id = ?",
                Integer.class, mentor.mentorId()));
    }

    @Test
    void backToBackTimes_andOtherMentors_doNotConflict() throws Exception {
        Mentor mentor = mentorWithProfile();
        doPost("/api/availability", mentor.session(), weekly(Map.of())).andExpect(status().isCreated());

        doPost("/api/availability", mentor.session(), weekly(Map.of("startTime", "16:00", "endTime", "17:00")))
                .andExpect(status().isCreated());
        doPost("/api/availability", mentorWithProfile().session(), weekly(Map.of())).andExpect(status().isCreated());
    }

    @Test
    void publishingTheSameTimesTwiceAtOnce_savesThemOnce() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 10; round++) {
                Mentor mentor = mentorWithProfile();
                CyclicBarrier start = new CyclicBarrier(2);
                Callable<Integer> publish = () -> {
                    start.await();
                    return doPost("/api/availability", mentor.session(), weekly(Map.of()))
                            .andReturn().getResponse().getStatus();
                };
                Future<Integer> first = pool.submit(publish);
                Future<Integer> second = pool.submit(publish);

                assertEquals(List.of(201, 409), List.of(first.get(), second.get()).stream().sorted().toList());
                assertEquals(8, slotRows(mentor));
            }
        } finally {
            pool.shutdown();
        }
    }

    @Test
    void onlineSlots_keepTheLinkAndDropTheRoom() throws Exception {
        doPost("/api/availability", mentorWithProfile().session(),
                weekly(Map.of("mode", "ONLINE", "meetingLink", "https://meet.example.com/abc")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slots[0].meetingLink").value("https://meet.example.com/abc"))
                .andExpect(jsonPath("$.slots[0].room").isEmpty());
    }

    @Test
    void invalidSchedules_return400() throws Exception {
        Session mentor = mentorWithProfile().session();
        List<Map<String, Object>> invalid = List.of(
                Map.of("endTime", "14:00"),
                Map.of("endTime", "15:45"),
                Map.of("endDate", FIRST_DAY.minusDays(1).toString()),
                Map.of("endDate", FIRST_DAY.plusWeeks(27).toString()),
                Map.of("startDate", FIRST_DAY.minusWeeks(5).toString(), "endDate", FIRST_DAY.minusWeeks(4).toString()),
                Map.of("slotMinutes", 5),
                Map.of("capacity", 0),
                Map.of("dayOfWeek", "FUNDAY"),
                Map.of("room", " "),
                Map.of("mode", "ONLINE"),
                Map.of("mode", "ONLINE", "meetingLink", "javascript:alert(1)"));

        for (Map<String, Object> changes : invalid) {
            int actual = doPost("/api/availability", mentor, weekly(changes)).andReturn().getResponse().getStatus();
            assertEquals(400, actual, changes.toString());
        }
    }

    @Test
    void onlyMentorsWithAProfile_canPublish() throws Exception {
        doPost("/api/availability", null, weekly(Map.of())).andExpect(status().isUnauthorized());
        doPost("/api/availability", register("STUDENT"), weekly(Map.of())).andExpect(status().isForbidden());
        doGet("/api/availability/slots", register("STUDENT")).andExpect(status().isForbidden());
        doPost("/api/availability", register("MENTOR"), weekly(Map.of())).andExpect(status().isConflict());
    }

    @Test
    void mentorsOnlySeeTheirOwnSlots() throws Exception {
        doPost("/api/availability", mentorWithProfile().session(), weekly(Map.of())).andExpect(status().isCreated());

        doGet("/api/availability/slots", mentorWithProfile().session())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void database_refusesMoreBookingsThanCapacity() throws Exception {
        Mentor mentor = mentorWithProfile();
        JsonNode published = body(doPost("/api/availability", mentor.session(), weekly(Map.of())));
        long slotId = published.get("slots").get(0).get("slotId").asLong();

        assertThrows(DataIntegrityViolationException.class,
                () -> jdbc.update("UPDATE slots SET booked_count = 4 WHERE slot_id = ?", slotId));
    }
}
