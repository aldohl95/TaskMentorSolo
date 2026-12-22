package com.taskmentor.taskmentor.dto;

import java.util.List;

public record SessionChangePreview(List<Long> cancelledSessionIds, List<Long> keptSessionIds, List<Long> bookingIds) {
}
