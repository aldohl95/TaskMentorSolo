package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.Booking;

import java.time.OffsetDateTime;
import java.time.ZoneId;

public record CancelledBookingResponse(
        Long bookingId,
        String firstName,
        String lastName,
        String email,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt) {

    public static CancelledBookingResponse from(Booking booking, ZoneId zone) {
        return new CancelledBookingResponse(
                booking.getBookingId(),
                booking.getStudent().getFirstName(),
                booking.getStudent().getLastName(),
                booking.getStudent().getUser().getEmail(),
                booking.getSlot().getStartsAt().atZone(zone).toOffsetDateTime(),
                booking.getSlot().getEndsAt().atZone(zone).toOffsetDateTime());
    }
}
