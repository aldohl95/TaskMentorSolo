package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.exception.BadRequestException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoField;

public record MoveTarget(SessionScope scope, LocalDate date, DayOfWeek dayOfWeek, LocalTime startTime) {

    public MoveTarget {
        boolean weekly = scope == SessionScope.LATER;
        if (weekly ? dayOfWeek == null : date == null) {
            throw new BadRequestException(weekly ? "Choose a day of the week" : "Choose a date");
        }
    }

    boolean weekly() {
        return scope == SessionScope.LATER;
    }

    LocalDate dateFor(LocalDate sessionDate) {
        return weekly() ? sessionDate.with(ChronoField.DAY_OF_WEEK, dayOfWeek.getValue()) : date;
    }

    DayOfWeek day() {
        return weekly() ? dayOfWeek : date.getDayOfWeek();
    }
}
