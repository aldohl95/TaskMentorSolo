package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.AttendanceSource;
import com.taskmentor.taskmentor.enums.AttendanceStatus;

public record AttendeeResponse(Long attendanceId, Long bookingId, String studentName, AttendanceSource source,
                               AttendanceStatus status, String reason) {
}
