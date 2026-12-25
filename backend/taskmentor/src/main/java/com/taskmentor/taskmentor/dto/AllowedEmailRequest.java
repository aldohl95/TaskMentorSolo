package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AllowedEmailRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        @Size(max = 255, message = "Email must be at most 255 characters") String email) {

    public AllowedEmailRequest {
        email = User.normalizeEmail(email);
    }
}
