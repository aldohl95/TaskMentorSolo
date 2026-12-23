package com.taskmentor.taskmentor.util;

import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class CampusTime {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US);
    private static final DateTimeFormatter DAY_AND_TIME = DateTimeFormatter.ofPattern("EEEE, MMM d, h:mm a", Locale.US);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    private CampusTime() {
    }

    public static OffsetDateTime at(Instant instant, ZoneId campusZone) {
        return instant.atZone(campusZone).toOffsetDateTime();
    }

    public static String describe(LocalTime from, LocalTime to) {
        return TIME.format(from) + " to " + TIME.format(to);
    }

    public static String describeDay(Instant at, ZoneId campusZone) {
        return DAY.format(at.atZone(campusZone));
    }

    public static String describe(Instant at, ZoneId campusZone) {
        return DAY_AND_TIME.format(at.atZone(campusZone));
    }

    public static String describe(Instant startsAt, Instant endsAt, ZoneId campusZone) {
        return DAY_AND_TIME.format(startsAt.atZone(campusZone)) + " to " + TIME.format(endsAt.atZone(campusZone));
    }
}
