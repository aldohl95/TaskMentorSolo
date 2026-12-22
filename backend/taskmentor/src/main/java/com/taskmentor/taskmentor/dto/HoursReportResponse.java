package com.taskmentor.taskmentor.dto;

import java.time.LocalDate;
import java.util.List;

public record HoursReportResponse(LocalDate from, LocalDate to, List<HoursReportRow> rows, int studentMinutes,
                                  int tutorMinutes) {
}
