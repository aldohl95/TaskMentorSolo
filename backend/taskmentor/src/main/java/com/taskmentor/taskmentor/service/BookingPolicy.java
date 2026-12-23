package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.Slot;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Component
public class BookingPolicy {

    private final int maxUpcoming;
    private final Duration inPersonNotice;
    private final Duration onlineNotice;
    private final Duration mentorCancelNotice;

    public BookingPolicy(@Value("${booking.max-upcoming}") int maxUpcoming,
                         @Value("${booking.cancel-notice.in-person}") Duration inPersonNotice,
                         @Value("${booking.cancel-notice.online}") Duration onlineNotice,
                         @Value("${booking.mentor-cancel-notice}") Duration mentorCancelNotice) {
        this.maxUpcoming = maxUpcoming;
        this.inPersonNotice = inPersonNotice;
        this.onlineNotice = onlineNotice;
        this.mentorCancelNotice = mentorCancelNotice;
    }

    public int maxUpcoming() {
        return maxUpcoming;
    }

    public Instant cancelUntil(Slot slot) {
        return slot.getStartsAt().minus(slot.getMode() == MeetingMode.IN_PERSON ? inPersonNotice : onlineNotice);
    }

    public boolean bookedBeforeTheMove(Booking booking) {
        Instant movedAt = booking.getSlot().getMovedAt();
        return movedAt != null && booking.getCreatedAt().isBefore(movedAt);
    }

    public Instant cancelUntil(Booking booking) {
        return bookedBeforeTheMove(booking) ? booking.getSlot().getStartsAt() : cancelUntil(booking.getSlot());
    }

    public boolean canCancel(Booking booking, Instant now) {
        return now.isBefore(cancelUntil(booking));
    }

    public ContactDetails contactDetails(Booking booking, Instant now) {
        Slot slot = booking.getSlot();
        if (booking.getStatus() != BookingStatus.BOOKED || !now.isBefore(slot.getEndsAt())) {
            return ContactDetails.HIDDEN;
        }
        return new ContactDetails(slot.getMeetingLink(), slot.getMentor().getUser().getEmail(),
                booking.getStudent().getUser().getEmail());
    }

    public Duration mentorCancelNotice() {
        return mentorCancelNotice;
    }

    public boolean mentorCanCancel(Slot slot, Instant now) {
        return mentorCanCancel(slot.getStartsAt(), now);
    }

    public boolean mentorCanCancel(Instant startsAt, Instant now) {
        return now.isBefore(startsAt.minus(mentorCancelNotice));
    }

    public boolean canMove(Instant oldStartsAt, Instant newStartsAt, Instant now) {
        return mentorCanCancel(oldStartsAt, now) && mentorCanCancel(newStartsAt, now);
    }

    public String mentorNotice() {
        long minutes = mentorCancelNotice.toMinutes();
        if (minutes % 60 != 0) {
            return minutes + (minutes == 1 ? " minute" : " minutes");
        }
        long hours = minutes / 60;
        return hours + (hours == 1 ? " hour" : " hours");
    }

    public String tooLateToMove() {
        return "Sessions can be moved up to " + mentorNotice() + " before they start, to a time at least that far away";
    }
}
