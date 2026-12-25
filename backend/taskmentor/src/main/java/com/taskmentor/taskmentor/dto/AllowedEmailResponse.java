package com.taskmentor.taskmentor.dto;

import java.time.OffsetDateTime;

public record AllowedEmailResponse(Long allowedEmailId, String email, OffsetDateTime addedAt, boolean signedUp) {
}
