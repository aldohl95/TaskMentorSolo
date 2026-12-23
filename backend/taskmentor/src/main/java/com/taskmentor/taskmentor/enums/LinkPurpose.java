package com.taskmentor.taskmentor.enums;

import java.time.Duration;

public enum LinkPurpose {
    PASSWORD_RESET(Duration.ofMinutes(60), 3),
    VERIFY_EMAIL(Duration.ofHours(24), 3);

    private final Duration lifetime;
    private final int maxPerHour;

    LinkPurpose(Duration lifetime, int maxPerHour) {
        this.lifetime = lifetime;
        this.maxPerHour = maxPerHour;
    }

    public Duration lifetime() {
        return lifetime;
    }

    public int maxPerHour() {
        return maxPerHour;
    }
}
