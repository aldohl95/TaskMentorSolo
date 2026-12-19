package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DropCourseRequest(
        boolean keepBookings,
        @Pattern(regexp = "(?s).*\\S.*", message = "Tell your students why their sessions are cancelled")
        @Size(max = 500, message = "Reason must be at most 500 characters") String cancelReason) {
}
