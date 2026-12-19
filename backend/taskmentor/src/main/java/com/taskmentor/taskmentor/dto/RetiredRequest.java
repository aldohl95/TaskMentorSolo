package com.taskmentor.taskmentor.dto;

import jakarta.validation.constraints.NotNull;

public record RetiredRequest(@NotNull(message = "Say whether the subject is retired") Boolean retired) {
}
