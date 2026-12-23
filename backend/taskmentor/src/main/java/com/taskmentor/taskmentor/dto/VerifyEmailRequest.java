package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
        @NotBlank(message = "The link is missing its token")
        @Size(max = 100, message = "The link's token must be at most 100 characters") String token) {
}
