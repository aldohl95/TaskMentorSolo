package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.AttendanceStatus;

import java.time.OffsetDateTime;

public record CheckInResponse(Long attendanceId, Long slotId, OffsetDateTime startsAt, OffsetDateTime endsAt,
                              String mentorName, AttendanceStatus status) {
}
