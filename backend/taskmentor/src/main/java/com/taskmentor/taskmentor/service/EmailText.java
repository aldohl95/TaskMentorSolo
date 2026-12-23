package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.util.CampusTime;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Locale;

final class EmailText {

    static final String SIGN_OFF = "TaskMentor\n";

    private final String appUrl;
    private final ZoneId campusZone;

    EmailText(String appUrl, ZoneId campusZone) {
        this.appUrl = appUrl;
        this.campusZone = campusZone;
    }

    String dashboard() {
        return appUrl + "/dashboard";
    }

    String session(SessionLine session) {
        return when(session.startsAt(), session.endsAt()) + ", "
                + place(session.mode(), session.building(), session.room());
    }

    String when(Instant startsAt, Instant endsAt) {
        return CampusTime.describe(startsAt, endsAt, campusZone)
                + " (" + campusZone.getDisplayName(TextStyle.FULL, Locale.US) + ")";
    }

    private static String place(MeetingMode mode, String building, String room) {
        if (mode == MeetingMode.ONLINE) {
            return "online";
        }
        return room == null || room.isBlank() ? building : building + " " + room;
    }
}
