package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.Slot;

import java.util.List;

public record CancelledSessions(List<Slot> sessions, List<Booking> bookings) {
}
