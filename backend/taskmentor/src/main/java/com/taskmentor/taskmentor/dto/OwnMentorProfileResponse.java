package com.taskmentor.taskmentor.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.taskmentor.taskmentor.enums.ApprovalStatus;

public record OwnMentorProfileResponse(
        @JsonUnwrapped MentorProfileResponse profile,
        ApprovalStatus approvalStatus,
        String refusalReason) {
}
