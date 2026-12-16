package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.Slot;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

final class SlotSchedule {

    private SlotSchedule() {
    }

    static List<Slot> futureSlots(AvailabilityRule rule, ZoneId campusZone, Instant now) {
        long slotsPerDay = Duration.between(rule.getStartTime(), rule.getEndTime()).toMinutes() / rule.getSlotMinutes();
        Duration length = Duration.ofMinutes(rule.getSlotMinutes());
        List<Slot> slots = new ArrayList<>();

        LocalDate date = rule.getStartDate().with(TemporalAdjusters.nextOrSame(rule.getDayOfWeek()));
        for (; !date.isAfter(rule.getEndDate()); date = date.plusWeeks(1)) {
            for (int i = 0; i < slotsPerDay; i++) {
                LocalTime time = rule.getStartTime().plusMinutes((long) i * rule.getSlotMinutes());
                Instant startsAt = date.atTime(time).atZone(campusZone).toInstant();
                if (startsAt.isAfter(now)) {
                    slots.add(new Slot(rule, startsAt, startsAt.plus(length)));
                }
            }
        }
        return slots;
    }
}
