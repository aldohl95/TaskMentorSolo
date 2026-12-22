package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.AttendanceStatus;

import java.time.OffsetDateTime;

public record AdminAttendanceResponse(Long attendanceId, Long slotId, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                      String mentorName, String studentName, String collegeId, Integer minutes,
                                      AttendanceStatus status, String reason) {
}
