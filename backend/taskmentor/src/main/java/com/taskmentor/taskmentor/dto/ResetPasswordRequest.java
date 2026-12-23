package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "The link is missing its token")
        @Size(max = 100, message = "The link's token must be at most 100 characters") String token,
        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        @Size(max = 72, message = "Password must be at most 72 characters") String password) {
}
