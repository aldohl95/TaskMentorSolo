package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.User;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StudentSearchRequest(
        @NotBlank(message = "Enter the student's whole email")
        @Size(max = 255, message = "Email must be at most 255 characters") String email) {

    public StudentSearchRequest {
        email = User.normalizeEmail(email);
    }
}
