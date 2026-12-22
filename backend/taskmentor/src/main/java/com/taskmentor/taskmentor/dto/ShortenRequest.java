package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.SessionScope;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;
import java.util.List;

public record ShortenRequest(
        @NotNull(message = "Choose which sessions to change") SessionScope scope,
        @NotNull(message = "Start time is required") LocalTime startTime,
        @NotNull(message = "End time is required") LocalTime endTime,
        List<@NotNull Long> seenBookingIds,
        @Pattern(regexp = "(?s).*\\S.*", message = "Tell your students why their bookings are cancelled")
        @Size(max = 500, message = "Reason must be at most 500 characters") String cancelReason) {
    public ShortenRequest {
        seenBookingIds = seenBookingIds == null ? List.of() : seenBookingIds;
    }
}
