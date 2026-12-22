package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.taskmentor.taskmentor.enums.ApprovalStatus;

import java.time.Instant;
import java.util.List;

public record AdminMentorResponse(
        @JsonUnwrapped MentorProfileResponse profile,
        String email,
        ApprovalStatus approvalStatus,
        String refusalReason,
        Instant submittedAt,
        List<CourseResponse> courses,
        boolean alsoStudent) {
}
