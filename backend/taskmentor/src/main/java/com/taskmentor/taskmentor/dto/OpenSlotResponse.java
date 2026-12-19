package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.MeetingMode;

import java.time.OffsetDateTime;
import java.util.List;

public record OpenSlotResponse(
        Long slotId,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        int seatsLeft,
        MeetingMode mode,
        String building,
        String room,
        OffsetDateTime cancelUntil,
        boolean coursesOnly,
        List<TaskCourseResponse> courses) {
}
