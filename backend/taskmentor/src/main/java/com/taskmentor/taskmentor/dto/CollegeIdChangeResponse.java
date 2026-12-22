package com.taskmentor.taskmentor.dto;

import java.time.OffsetDateTime;

public record CollegeIdChangeResponse(String oldId, String newId, String reason, OffsetDateTime changedAt) {
}
