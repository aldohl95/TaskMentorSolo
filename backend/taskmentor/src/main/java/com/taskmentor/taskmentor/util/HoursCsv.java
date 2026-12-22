package com.taskmentor.taskmentor.util;

import com.taskmentor.taskmentor.dto.HoursReportResponse;
import com.taskmentor.taskmentor.dto.HoursReportRow;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class HoursCsv {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.US);
    private static final String RISKY_FIRST = "=+-@\t\r";

    private HoursCsv() {
    }

    public static ResponseEntity<String> forTutor(HoursReportResponse report) {
        return download(write(report, false), report);
    }

    public static ResponseEntity<String> forAdmin(HoursReportResponse report) {
        return download(write(report, true), report);
    }

    private static ResponseEntity<String> download(String csv, HoursReportResponse report) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("hours-" + report.from() + "-to-" + report.to() + ".csv").build().toString())
                .body(csv);
    }

    private static String write(HoursReportResponse report, boolean withTutor) {
        List<String> lines = new ArrayList<>();
        lines.add(line(columns(withTutor, "Date", "Start", "End", "Tutor", "Course", "Student", "College ID", "Minutes",
                "Status", "Counted")));
        for (HoursReportRow row : report.rows()) {
            lines.add(line(columns(withTutor, row.startsAt().toLocalDate().toString(), TIME.format(row.startsAt()), TIME.format(row.endsAt()),
                    row.tutorName(), row.course(), who(row), collegeId(row), String.valueOf(row.minutes()),
                    status(row), row.counted() ? "Yes" : "No")));
        }
        lines.add("");
        lines.add(line(List.of("Total student-minutes", String.valueOf(report.studentMinutes()))));
        lines.add(line(List.of("Total tutor-minutes", String.valueOf(report.tutorMinutes()))));
        return "\uFEFF" + String.join("\r\n", lines) + "\r\n";
    }

    private static List<String> columns(boolean withTutor, String date, String start, String end, String tutor,
                                        String... rest) {
        return Stream.concat(withTutor ? Stream.of(date, start, end, tutor) : Stream.of(date, start, end),
                Stream.of(rest)).toList();
    }

    private static String who(HoursReportRow row) {
        return switch (row.kind()) {
            case STUDENT -> row.studentName();
            case NOBODY_CAME -> "Nobody came";
            case NO_CHECK_INS -> "No check-ins";
            case WALK_INS -> "Unverified walk-ins: " + row.walkIns();
        };
    }

    private static String collegeId(HoursReportRow row) {
        return switch (row.kind()) {
            case STUDENT -> row.collegeId() == null ? "No ID" : row.collegeId();
            case NOBODY_CAME, NO_CHECK_INS, WALK_INS -> "";
        };
    }

    private static String status(HoursReportRow row) {
        return switch (row.status()) {
            case WAITING -> "Waiting";
            case CONFIRMED -> "Confirmed";
            case DISPUTED -> "Disputed";
            case ADMIN_CONFIRMED -> "Confirmed by an admin";
            case REJECTED -> "Rejected";
            case UNVERIFIED -> "Unverified";
        };
    }

    private static String line(List<String> cells) {
        return cells.stream().map(HoursCsv::cell).collect(Collectors.joining(","));
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && RISKY_FIRST.indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
