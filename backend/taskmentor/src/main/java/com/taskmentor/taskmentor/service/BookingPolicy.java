package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.MeetingMode;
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

    public BookingPolicy(@Value("${booking.max-upcoming}") int maxUpcoming,
                         @Value("${booking.cancel-notice.in-person}") Duration inPersonNotice,
                         @Value("${booking.cancel-notice.online}") Duration onlineNotice) {
        this.maxUpcoming = maxUpcoming;
        this.inPersonNotice = inPersonNotice;
        this.onlineNotice = onlineNotice;
    }

    public int maxUpcoming() {
        return maxUpcoming;
    }

    public Instant cancelUntil(Slot slot) {
        return slot.getStartsAt().minus(slot.getMode() == MeetingMode.IN_PERSON ? inPersonNotice : onlineNotice);
    }

    public boolean canCancel(Slot slot, Instant now) {
        return now.isBefore(cancelUntil(slot));
    }
}
