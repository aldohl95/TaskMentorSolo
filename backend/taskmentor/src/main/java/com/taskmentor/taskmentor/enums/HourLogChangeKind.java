package com.taskmentor.taskmentor.enums;

public enum HourLogChangeKind {
    LOGGED, MINUTES, WALK_INS, ADDED, REMOVED, CONFIRMED, DISPUTED, ADMIN_CONFIRMED, REJECTED;

    public static HourLogChangeKind of(AttendanceStatus decision) {
        return valueOf(decision.name());
    }

    public static HourLogChangeKind of(HourLogStatus decision) {
        return valueOf(decision.name());
    }
}
