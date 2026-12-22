package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.ReportRowKind;
import com.taskmentor.taskmentor.enums.ReportRowStatus;

import java.time.OffsetDateTime;

public record HoursReportRow(Long slotId, ReportRowKind kind, OffsetDateTime startsAt, OffsetDateTime endsAt,
                             String tutorName, String course, String studentName, String collegeId, int minutes,
                             Integer walkIns, ReportRowStatus status, boolean counted) {
}
