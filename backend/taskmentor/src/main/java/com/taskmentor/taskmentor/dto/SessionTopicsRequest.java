package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.SessionScope;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SessionTopicsRequest(
        @NotNull(message = "Choose which sessions to change") SessionScope scope,
        List<@NotNull Long> courseIds,
        List<@NotNull Long> seenBookingIds,
        @Pattern(regexp = "(?s).*\\S.*", message = "Tell your students why their bookings are cancelled")
        @Size(max = 500, message = "Reason must be at most 500 characters") String cancelReason) {

    public SessionTopicsRequest {
        seenBookingIds = seenBookingIds == null ? List.of() : seenBookingIds;
    }
}
