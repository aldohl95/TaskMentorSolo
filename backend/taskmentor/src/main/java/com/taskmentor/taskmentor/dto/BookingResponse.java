package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.enums.MeetingMode;

import java.time.OffsetDateTime;
import java.util.List;

public record BookingResponse(
        Long bookingId,
        Long slotId,
        StudentProfileResponse student,
        MentorProfileResponse mentor,
        TaskResponse task,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        MeetingMode mode,
        String building,
        String room,
        String meetingLink,
        String mentorEmail,
        String studentEmail,
        BookingStatus status,
        String studentMsg,
        OffsetDateTime cancelUntil,
        OffsetDateTime createdAt,
        OffsetDateTime cancelledAt,
        CancelledBy cancelledBy,
        String cancelReason,
        boolean canBookAgain,
        OffsetDateTime movedAt,
        List<Long> overlapsBookingIds) {
}
