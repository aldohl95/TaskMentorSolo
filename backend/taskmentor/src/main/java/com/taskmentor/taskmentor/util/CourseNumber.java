package com.taskmentor.taskmentor.util;

import java.util.Comparator;
import java.util.Locale;

public final class CourseNumber {

    public static final Comparator<String> ORDER =
            Comparator.comparingLong(CourseNumber::leadingNumber).thenComparing(Comparator.naturalOrder());

    private CourseNumber() {
    }

    public static String tidy(String typed) {
        return typed.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    private static long leadingNumber(String courseNumber) {
        String digits = courseNumber.replaceFirst("\\D.*", "");
        return digits.isEmpty() ? Long.MAX_VALUE : Long.parseLong(digits);
    }
}
