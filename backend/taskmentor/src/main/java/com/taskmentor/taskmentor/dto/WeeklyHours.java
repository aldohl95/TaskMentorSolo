package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.taskmentor.taskmentor.model.AvailabilityRule;

import java.time.LocalTime;

public record WeeklyHours(
        @JsonFormat(pattern = "HH:mm") LocalTime from,
        @JsonFormat(pattern = "HH:mm") LocalTime to,
        int sessionMinutes) {

    public static WeeklyHours of(AvailabilityRule rule) {
        return new WeeklyHours(rule.getStartTime(), rule.getEndTime(), rule.getSlotMinutes());
    }
}
