package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SettleReasonRequest(
        @NotBlank(message = "Tell the tutor and student why")
        @Size(max = 500, message = "Reason must be at most 500 characters") String reason) {
}
