package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BookingRequest(
        @NotNull(message = "Slot ID is required") Long slotId,
        Long taskId,
        @Size(max = 1000, message = "Message must be at most 1000 characters") String studentMsg) {
}
