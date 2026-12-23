package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.function.Supplier;

@Component
public class MentorTimes {

    public record Span(Instant startsAt, Instant endsAt) {
    }

    private static final String OVERLAP_CONSTRAINT = "slots_no_mentor_overlap";
    private static final String OVERLAP_MESSAGE = "These times overlap slots you already published";

    private final StudentProfileRepository studentProfileRepository;
    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final ZoneId campusZone;

    MentorTimes(StudentProfileRepository studentProfileRepository, BookingRepository bookingRepository,
                SlotRepository slotRepository, @Value("${campus.timezone}") ZoneId campusZone) {
        this.studentProfileRepository = studentProfileRepository;
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.campusZone = campusZone;
    }

    public void lockOwnStudentRow(Long userId) {
        studentProfileRepository.findByUserIdForUpdate(userId);
    }

    public void requireNotBooked(Long userId, Collection<Span> times, Instant now) {
        for (Slot booked : bookingRepository.findBookedSlotsOf(userId, now)) {
            if (times.stream().anyMatch(time -> booked.overlaps(time.startsAt(), time.endsAt()))) {
                throw new ConflictException("You booked a session at that time ("
                        + CampusTime.describe(booked.getStartsAt(), booked.getEndsAt(), campusZone)
                        + "). Cancel it first, or choose other times");
            }
        }
    }

    public void requireNoOverlap(Long mentorId, Collection<Span> times, Collection<Long> movingSlotIds) {
        Instant from = times.stream().map(Span::startsAt).min(Comparator.naturalOrder()).orElseThrow();
        Instant to = times.stream().map(Span::endsAt).max(Comparator.naturalOrder()).orElseThrow();
        boolean overlaps = slotRepository.findOpenForMentorBetween(mentorId, from, to).stream()
                .filter(slot -> !movingSlotIds.contains(slot.getSlotId()))
                .anyMatch(slot -> times.stream().anyMatch(time -> slot.overlaps(time.startsAt(), time.endsAt())));
        if (overlaps) {
            throw new ConflictException(OVERLAP_MESSAGE);
        }
    }

    public <T> T withoutOverlap(Supplier<T> save) {
        try {
            return save.get();
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(OVERLAP_CONSTRAINT)) {
                throw new ConflictException(OVERLAP_MESSAGE);
            }
            throw e;
        }
    }
}
