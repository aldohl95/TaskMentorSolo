package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SessionCancelRequest(
        @NotBlank(message = "Tell your students why the session is cancelled")
        @Size(max = 500, message = "Reason must be at most 500 characters") String reason) {
}
