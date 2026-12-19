package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.util.CourseNumber;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CourseRequest(
        @NotNull(message = "Choose a subject") Long subjectId,
        @NotNull(message = "Course number is required")
        @Pattern(regexp = "[A-Z0-9]{1,10}", message = "Use 1 to 10 letters or numbers") String number) {

    public CourseRequest {
        number = number == null ? null : CourseNumber.tidy(number);
    }
}
