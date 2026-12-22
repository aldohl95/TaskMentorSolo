package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.HourLogChangeKind;

import java.time.OffsetDateTime;

public record HourLogChangeResponse(HourLogChangeKind kind, String studentName, Integer oldValue, Integer newValue,
                                    OffsetDateTime changedAt) {
}
