package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubjectRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters") String name) {

    public SubjectRequest {
        name = name == null ? null : name.strip();
    }
}
