package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.Slot;

import java.time.Instant;

public record SessionLine(Instant startsAt, Instant endsAt, MeetingMode mode, String building, String room) {

    static SessionLine of(Slot slot) {
        return new SessionLine(slot.getStartsAt(), slot.getEndsAt(), slot.getMode(), slot.getBuilding(), slot.getRoom());
    }
}
