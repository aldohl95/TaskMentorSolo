package com.taskmentor.taskmentor.service;

import java.time.Instant;
import java.util.List;

public record SessionMove(Long slotId, Instant oldStartsAt, Instant newStartsAt, Instant newEndsAt) {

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
