package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.enums.SlotStatus;

import java.time.OffsetDateTime;
import java.util.List;

public record SlotResponse(
        Long slotId,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        int capacity,
        int bookedCount,
        SlotStatus status,
        MeetingMode mode,
        String building,
        String room,
        String meetingLink,
        boolean dropIn,
        String checkInCode,
        boolean coursesOnly,
        List<TaskCourseResponse> courses,
        WeeklyHours weeklyHours) {
}
