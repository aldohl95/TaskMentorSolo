package com.taskmentor.taskmentor.dto;

import java.util.List;

public record MovePreview(List<Long> movedSessionIds, List<Long> keptSessionIds, List<Long> bookingIds) {
}
