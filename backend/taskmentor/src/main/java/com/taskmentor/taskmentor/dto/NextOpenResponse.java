package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.util.CampusTime;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record NextOpenResponse(OffsetDateTime startsAt, boolean coursesOnly, List<TaskCourseResponse> courses) {

    public static NextOpenResponse from(Slot slot, ZoneId campusZone) {
        return new NextOpenResponse(CampusTime.at(slot.getStartsAt(), campusZone), slot.isCoursesOnly(),
                TaskCourseResponse.listedOn(slot));
    }
}
