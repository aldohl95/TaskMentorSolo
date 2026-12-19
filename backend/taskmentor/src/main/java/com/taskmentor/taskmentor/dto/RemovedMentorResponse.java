package com.taskmentor.taskmentor.dto;

import java.util.List;

public record RemovedMentorResponse(AdminMentorResponse mentor, List<CancelledBookingResponse> cancelledBookings) {
}
