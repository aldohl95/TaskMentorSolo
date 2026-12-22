package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CollegeIdChangeRequest(
        @NotNull(message = "College ID is required")
        @Pattern(regexp = "[0-9]{9}", message = "College ID must be exactly 9 digits") String collegeId,
        @NotBlank(message = "Say why the ID is changing")
        @Size(max = 500, message = "Reason must be at most 500 characters") String reason) {
}
