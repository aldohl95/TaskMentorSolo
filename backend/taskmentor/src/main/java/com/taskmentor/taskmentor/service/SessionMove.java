package com.taskmentor.taskmentor.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

public record SessionMove(Long slotId, Instant oldStartsAt, Instant newStartsAt, Instant newEndsAt) {

    Instant oldEndsAt() {
        return oldStartsAt.plus(Duration.between(newStartsAt, newEndsAt));
    }

    MentorTimes.Span newSpan() {
        return new MentorTimes.Span(newStartsAt, newEndsAt);
    }

    static List<Long> ids(List<SessionMove> moves) {
        return moves.stream().map(SessionMove::slotId).toList();
    }

    static List<MentorTimes.Span> newSpans(List<SessionMove> moves) {
        return moves.stream().map(SessionMove::newSpan).toList();
    }
}
