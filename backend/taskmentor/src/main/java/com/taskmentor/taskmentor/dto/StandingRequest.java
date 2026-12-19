package com.taskmentor.taskmentor.dto;

import com.taskmentor.taskmentor.enums.Standing;
import jakarta.validation.constraints.NotNull;

public record StandingRequest(@NotNull(message = "Choose a standing") Standing standing) {
}
