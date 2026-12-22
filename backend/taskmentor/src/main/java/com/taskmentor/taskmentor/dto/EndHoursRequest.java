package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EndHoursRequest(
        List<@NotNull Long> seenBookingIds,
        @NotBlank(message = "Tell your students why their sessions are cancelled")
        @Size(max = 500, message = "Reason must be at most 500 characters") String cancelReason) {
    public EndHoursRequest {
        seenBookingIds = seenBookingIds == null ? List.of() : seenBookingIds;
    }
}
