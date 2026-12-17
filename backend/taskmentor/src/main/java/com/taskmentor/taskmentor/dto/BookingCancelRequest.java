package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.Size;

public record BookingCancelRequest(@Size(max = 500, message = "Reason must be at most 500 characters") String reason) {
}
