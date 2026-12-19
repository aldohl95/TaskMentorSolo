package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.MeetingMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record AvailabilityRuleRequest(
        @NotNull(message = "Day of week is required")
        DayOfWeek dayOfWeek,

        @NotNull(message = "Start time is required")
        LocalTime startTime,

        @NotNull(message = "End time is required")
        LocalTime endTime,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        @NotNull(message = "End date is required")
        LocalDate endDate,

        @NotNull(message = "Slot length is required")
        @Min(value = 15, message = "Slots must be at least 15 minutes")
        @Max(value = 180, message = "Slots must be at most 180 minutes")
        Integer slotMinutes,

        @NotNull(message = "Capacity is required")
        @Min(value = 1, message = "Capacity must be at least 1")
        @Max(value = 50, message = "Capacity must be at most 50")
        Integer capacity,

        @NotNull(message = "Meeting mode is required")
        MeetingMode mode,

        @Size(max = 100, message = "Building must be at most 100 characters")
        String building,

        @Size(max = 50, message = "Room must be at most 50 characters")
        String room,

        @Size(max = 500, message = "Meeting link must be at most 500 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "Meeting link must start with http:// or https://")
        String meetingLink,

        List<@NotNull Long> courseIds) {
}
