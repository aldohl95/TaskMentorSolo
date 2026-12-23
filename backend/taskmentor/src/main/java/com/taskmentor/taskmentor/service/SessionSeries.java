package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.SlotRepository.SlotTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

@Component
class SessionSeries {

    record Series(List<SlotTime> sessions, SlotTime chosen) {
    }

    private final SlotRepository slotRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final ZoneId campusZone;

    SessionSeries(SlotRepository slotRepository, MentorProfileRepository mentorProfileRepository,
                  @Value("${campus.timezone}") ZoneId campusZone) {
        this.slotRepository = slotRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.campusZone = campusZone;
    }

    MentorProfile approvedMentor(Long userId) {
        MentorProfile mentor = mentorProfileRepository.findByUser_UserId(userId).orElseThrow(SessionSeries::sessionNotFound);
        mentor.requireApproved();
        return mentor;
    }

    MentorProfile lockApprovedMentor(Long userId) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(SessionSeries::sessionNotFound);
        mentor.requireApproved();
        return mentor;
    }

    Series around(Long slotId, MentorProfile mentor, Instant now) {
        List<SlotTime> sessions = slotRepository.findSeries(slotId, mentor.getMentorId());
        SlotTime chosen = sessions.stream().filter(slot -> slot.getSlotId().equals(slotId)).findAny()
                .orElseThrow(SessionSeries::sessionNotFound);
        if (chosen.getStatus() == SlotStatus.CANCELLED) {
            throw new ConflictException("This session was cancelled");
        }
        if (!chosen.getStartsAt().isAfter(now)) {
            throw new ConflictException("This session has already started");
        }
        return new Series(sessions, chosen);
    }

    List<SlotTime> upcoming(Series series, Instant now, Predicate<SlotTime> inScope) {
        return series.sessions().stream()
                .filter(slot -> slot.getStatus() == SlotStatus.OPEN && slot.getStartsAt().isAfter(now))
                .filter(inScope)
                .sorted(Comparator.comparing(SlotTime::getStartsAt))
                .toList();
    }

    LocalDate campusDay(SlotTime slot) {
        return slot.getStartsAt().atZone(campusZone).toLocalDate();
    }

    static List<Long> slotIds(List<SlotTime> slots) {
        return slots.stream().map(SlotTime::getSlotId).toList();
    }

    static NotFoundException sessionNotFound() {
        return new NotFoundException("Session not found");
    }
}
