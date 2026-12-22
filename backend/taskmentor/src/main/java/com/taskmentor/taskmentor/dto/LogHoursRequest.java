package com.taskmentor.taskmentor.dto;

import java.util.List;

public record LogHoursRequest(Integer minutes, List<Long> presentBookingIds, Integer walkIns) {
}
