package com.taskmentor.taskmentor.dto;

import java.util.List;

public record UncoveredBookingsResponse(List<Long> bookingIds, int tooSoonToCancel) {
}
