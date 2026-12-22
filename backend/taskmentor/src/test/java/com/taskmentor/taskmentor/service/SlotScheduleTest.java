package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.Slot;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SlotScheduleTest {

    private static final ZoneId PACIFIC = ZoneId.of("America/Los_Angeles");
    private static final Instant BEFORE_EVERYTHING = Instant.parse("2027-01-01T00:00:00Z");

    private static AvailabilityRule tuesdays(String from, String to, String firstDate, String lastDate) {
        return new AvailabilityRule(null, new AvailabilityRuleRequest(DayOfWeek.TUESDAY,
                LocalTime.parse(from), LocalTime.parse(to), LocalDate.parse(firstDate), LocalDate.parse(lastDate),
                30, 1, MeetingMode.ONLINE, null, null, "https://meet.example.com/x", null, false), BEFORE_EVERYTHING);
    }

    @Test
    void tenWeeksOfTwoHoursInHalfHourSlots_makesFortySlots() {
        List<Slot> slots = SlotSchedule.futureSlots(
                tuesdays("14:00", "16:00", "2027-01-05", "2027-03-09"), PACIFIC, BEFORE_EVERYTHING);

        assertEquals(40, slots.size());
        assertEquals(Instant.parse("2027-01-05T22:00:00Z"), slots.getFirst().getStartsAt());
        assertEquals(Instant.parse("2027-03-10T00:00:00Z"), slots.getLast().getEndsAt());
    }

    @Test
    void localTimeStaysTheSame_whenTheClocksChange() {
        List<Slot> slots = SlotSchedule.futureSlots(
                tuesdays("14:00", "14:30", "2027-03-09", "2027-03-16"), PACIFIC, BEFORE_EVERYTHING);

        assertEquals(List.of(Instant.parse("2027-03-09T22:00:00Z"), Instant.parse("2027-03-16T21:00:00Z")),
                slots.stream().map(Slot::getStartsAt).toList());
    }

    @Test
    void startsOnTheFirstMatchingDay_andIncludesTheEndDate() {
        List<Slot> slots = SlotSchedule.futureSlots(
                tuesdays("14:00", "14:30", "2027-01-06", "2027-01-19"), PACIFIC, BEFORE_EVERYTHING);

        assertEquals(List.of(LocalDate.parse("2027-01-12"), LocalDate.parse("2027-01-19")),
                slots.stream().map(s -> s.getStartsAt().atZone(PACIFIC).toLocalDate()).toList());
    }

    @Test
    void skipsSlotsThatHaveAlreadyStarted() {
        Instant twoThirtyPacific = Instant.parse("2027-01-05T22:30:00Z");
        List<Slot> slots = SlotSchedule.futureSlots(
                tuesdays("14:00", "16:00", "2027-01-05", "2027-01-05"), PACIFIC, twoThirtyPacific);

        assertEquals(2, slots.size());
        assertEquals(Instant.parse("2027-01-05T23:00:00Z"), slots.getFirst().getStartsAt());
    }
}
