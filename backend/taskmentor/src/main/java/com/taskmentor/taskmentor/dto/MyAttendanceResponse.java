package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.AttendanceSource;
import com.taskmentor.taskmentor.enums.AttendanceStatus;

import java.time.OffsetDateTime;

public record MyAttendanceResponse(Long attendanceId, Long slotId, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                   String mentorName, Integer minutes, AttendanceSource source,
                                   AttendanceStatus status, boolean waitingForAdmin, String reason) {
}
