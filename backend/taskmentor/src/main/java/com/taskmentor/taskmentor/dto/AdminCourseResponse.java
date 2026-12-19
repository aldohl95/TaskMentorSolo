package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import java.time.Instant;

public record AdminCourseResponse(
        @JsonUnwrapped CourseResponse course,
        MentorProfileResponse mentor,
        String email,
        Instant requestedAt,
        long approvedTutors) {
}
