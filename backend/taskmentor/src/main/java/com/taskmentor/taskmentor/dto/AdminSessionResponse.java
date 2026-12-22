package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.HourLogStatus;

import java.time.OffsetDateTime;

public record AdminSessionResponse(Long hourLogId, Long slotId, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                   String mentorName, boolean dropIn, int minutes, int walkIns, HourLogStatus status,
                                   String reason) {
}
