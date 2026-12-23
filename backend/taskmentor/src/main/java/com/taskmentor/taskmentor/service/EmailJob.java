package com.taskmentor.taskmentor.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@ConditionalOnProperty(name = "email.job.enabled", havingValue = "true")
class EmailJob {

    private final EmailOutbox outbox;
    private final OneTimeLinks links;

    EmailJob(EmailOutbox outbox, OneTimeLinks links) {
        this.outbox = outbox;
        this.links = links;
    }

    @Scheduled(fixedDelayString = "${email.send-interval}")
    void run() {
        Instant now = Instant.now();
        outbox.sendDue(now);
        outbox.deleteOldSent(now);
        links.deleteOld(now);
    }
}
