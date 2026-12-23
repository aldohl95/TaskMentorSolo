package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.util.CampusTime;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.List;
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
        return page("/dashboard");
    }

    String openTaskMentor() {
        return "Open TaskMentor: " + dashboard();
    }

    static Email email(String to, String firstName, String subject, List<String> paragraphs) {
        return new Email(to, subject, "Hi " + firstName + ",\n\n" + paragraphs(paragraphs) + SIGN_OFF);
    }

    static String oneLine(String value) {
        return value == null ? null : value.strip().replaceAll("\\s*\\R\\s*", " ");
    }

    String bookings() {
        return page("/bookings");
    }

    String findTutor() {
        return page("/find");
    }

    String openSchedule() {
        return "Open TaskMentor: " + page("/mentor/schedule");
    }

    static String paragraphs(List<String> paragraphs) {
        StringBuilder text = new StringBuilder();
        paragraphs.forEach(paragraph -> text.append(paragraph).append("\n\n"));
        return text.toString();
    }

    String page(String path) {
        return appUrl + path;
    }

    String session(SessionLine session) {
        return when(session.startsAt(), session.endsAt()) + ", "
                + place(session.mode(), session.building(), session.room());
    }

    String when(Instant startsAt, Instant endsAt) {
        return CampusTime.describe(startsAt, endsAt, campusZone) + zone();
    }

    String when(Instant at) {
        return CampusTime.describe(at, campusZone) + zone();
    }

    String day(Instant at) {
        return CampusTime.describeDay(at, campusZone);
    }

    private String zone() {
        return " (" + campusZone.getDisplayName(TextStyle.FULL, Locale.US) + ")";
    }

    private static String place(MeetingMode mode, String building, String room) {
        if (mode == MeetingMode.ONLINE) {
            return "online";
        }
        return room == null || room.isBlank() ? building : building + " " + room;
    }
}
