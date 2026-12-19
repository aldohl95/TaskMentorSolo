package com.taskmentor.taskmentor.dto;

import java.time.OffsetDateTime;

public record CancelledBookingResponse(
        Long bookingId,
        String firstName,
        String lastName,
        String email,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt) {
}
