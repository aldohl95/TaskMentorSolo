package com.taskmentor.taskmentor.dto;

import java.util.List;

public record WithdrawnCourseResponse(List<CancelledBookingResponse> cancelledBookings) {
}
