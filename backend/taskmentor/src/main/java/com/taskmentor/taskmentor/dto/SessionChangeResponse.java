package com.taskmentor.taskmentor.dto;

public record SessionChangeResponse(int cancelledSessions, int keptSessions, int cancelledBookings) {
}
