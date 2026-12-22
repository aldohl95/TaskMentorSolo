package com.taskmentor.taskmentor.dto;

import java.util.List;

public record ToSettleResponse(List<AdminAttendanceResponse> rows, List<AdminSessionResponse> sessions) {
}
