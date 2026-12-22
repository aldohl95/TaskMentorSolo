package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.HourLogStatus;

import java.util.List;

public record HourLogResponse(Long hourLogId, Long slotId, int minutes, int walkIns, HourLogStatus status,
                              String reason, List<AttendeeResponse> attendees, List<HourLogChangeResponse> changes) {
}
