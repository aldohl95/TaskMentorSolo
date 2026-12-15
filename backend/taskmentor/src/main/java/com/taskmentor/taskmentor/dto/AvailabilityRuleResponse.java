package com.taskmentor.taskmentor.dto;

import java.util.List;

public record AvailabilityRuleResponse(Long ruleId, List<SlotResponse> slots) {
}
