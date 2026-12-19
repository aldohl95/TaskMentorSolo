package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.Standing;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@FieldsFitStanding
public record MentorProfileRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 100, message = "First name must be at most 100 characters") String firstName,
        @NotBlank(message = "Last name is required")
        @Size(max = 100, message = "Last name must be at most 100 characters") String lastName,
        @Size(max = 2000, message = "Bio must be at most 2000 characters") String bio,
        @NotNull(message = "Choose your standing") Standing standing,
        @Size(max = 100, message = "Major must be at most 100 characters") String major,
        @Min(value = 1990, message = "Graduation year is out of range")
        @Max(value = 2100, message = "Graduation year is out of range") Integer gradYear,
        @Size(max = 100, message = "Department must be at most 100 characters") String department,
        @Size(max = 100, message = "Role title must be at most 100 characters") String roleTitle,
        @Size(max = 100, message = "Company must be at most 100 characters") String company,
        @Size(max = 50, message = "Years of experience must be at most 50 characters") String yrsExp,
        @Size(max = 1000, message = "Industries must be at most 1000 characters") String industries,
        @Size(max = 1000, message = "Expertise must be at most 1000 characters") String expertise,
        @Size(max = 500, message = "Photo URL must be at most 500 characters") String photoUrl,
        String refusalReasonSeen) {
}
