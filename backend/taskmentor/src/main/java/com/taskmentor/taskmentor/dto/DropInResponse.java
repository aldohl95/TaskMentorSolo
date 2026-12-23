package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.util.CampusTime;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record DropInResponse(
        Long slotId,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        MeetingMode mode,
        String building,
        String room,
        String meetingLink,
        List<TaskCourseResponse> courses) {

    public static DropInResponse from(Slot slot, ZoneId campusZone) {
        return new DropInResponse(slot.getSlotId(), CampusTime.at(slot.getStartsAt(), campusZone),
                CampusTime.at(slot.getEndsAt(), campusZone), slot.getMode(), slot.getBuilding(), slot.getRoom(),
                slot.getMeetingLink(), TaskCourseResponse.listedOn(slot));
    }
}
