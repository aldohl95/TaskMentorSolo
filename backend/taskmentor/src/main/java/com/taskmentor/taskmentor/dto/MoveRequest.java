package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.service.MoveTarget;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record MoveRequest(
        @NotNull(message = "Choose which sessions to move") SessionScope scope,
        LocalDate date,
        DayOfWeek dayOfWeek,
        @NotNull(message = "Start time is required") LocalTime startTime,
        List<@NotNull Long> seenBookingIds) {
    public MoveRequest {
        seenBookingIds = seenBookingIds == null ? List.of() : seenBookingIds;
    }

    public MoveTarget target() {
        return new MoveTarget(scope, date, dayOfWeek, startTime);
    }
}
