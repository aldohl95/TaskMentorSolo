package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.EndHoursRequest;
import com.taskmentor.taskmentor.dto.SessionChangePreview;
import com.taskmentor.taskmentor.dto.SessionChangeResponse;
import com.taskmentor.taskmentor.dto.ShortenRequest;
import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.SlotRepository.SlotTime;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Service
public class SessionShortening {

    private final SlotRepository slotRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final SlotBookings slotBookings;
    private final SessionSeries sessionSeries;
    private final ZoneId campusZone;

    public SessionShortening(SlotRepository slotRepository,
                             MentorProfileRepository mentorProfileRepository,
                             SlotBookings slotBookings,
                             SessionSeries sessionSeries,
                             @Value("${campus.timezone}") ZoneId campusZone) {
        this.slotRepository = slotRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotBookings = slotBookings;
        this.sessionSeries = sessionSeries;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public SessionChangePreview previewShorten(Long userId, Long slotId, SessionScope scope, LocalTime startTime,
                                               LocalTime endTime) {
        Instant now = Instant.now();
        List<SlotTime> sessions = toShorten(findApprovedMentor(userId), slotId, scope, startTime, endTime, now);
        return slotBookings.previewCancelOutsideNotice(SessionSeries.slotIds(sessions), now);
    }

    @Transactional
    public SessionChangeResponse shorten(Long userId, Long slotId, ShortenRequest request) {
        Instant now = Instant.now();
        List<SlotTime> sessions = toShorten(lockApprovedMentor(userId), slotId, request.scope(), request.startTime(),
                request.endTime(), now);
        return slotBookings.cancelSessionsOutsideNotice(SessionSeries.slotIds(sessions),
                Set.copyOf(request.seenBookingIds()), request.cancelReason(), now);
    }

    @Transactional(readOnly = true)
    public SessionChangePreview previewEndHours(Long userId, Long slotId) {
        Instant now = Instant.now();
        return slotBookings.previewCancelOutsideNotice(toEnd(findApprovedMentor(userId), slotId, now), now);
    }

    @Transactional
    public SessionChangeResponse endHours(Long userId, Long slotId, EndHoursRequest request) {
        Instant now = Instant.now();
        return slotBookings.cancelSessionsOutsideNotice(toEnd(lockApprovedMentor(userId), slotId, now),
                Set.copyOf(request.seenBookingIds()), request.cancelReason(), now);
    }

    private List<SlotTime> toShorten(MentorProfile mentor, Long slotId, SessionScope scope, LocalTime startTime,
                                     LocalTime endTime, Instant now) {
        if (scope == SessionScope.SESSION) {
            throw new BadRequestException("Choose this day or this and later days");
        }
        SessionSeries.Series series = sessionSeries.around(slotId, mentor, now);
        requireShorter(slotRepository.getReferenceById(slotId).getRule(), startTime, endTime);

        LocalDate day = sessionSeries.campusDay(series.chosen());
        List<SlotTime> removed = sessionSeries.upcoming(series, now, slot -> scope == SessionScope.DAY
                        ? sessionSeries.campusDay(slot).equals(day) : !sessionSeries.campusDay(slot).isBefore(day))
                .stream().filter(slot -> outside(slot, startTime, endTime)).toList();
        if (removed.isEmpty()) {
            throw new BadRequestException("These times don't remove any sessions");
        }
        requireASessionLeftEachDay(series, removed);
        return removed;
    }

    private List<Long> toEnd(MentorProfile mentor, Long slotId, Instant now) {
        SessionSeries.Series series = sessionSeries.around(slotId, mentor, now);
        return SessionSeries.slotIds(sessionSeries.upcoming(series, now,
                slot -> !slot.getStartsAt().isBefore(series.chosen().getStartsAt())));
    }

    private void requireASessionLeftEachDay(SessionSeries.Series series, List<SlotTime> removed) {
        List<LocalDate> emptied = removed.stream().map(sessionSeries::campusDay).distinct()
                .filter(day -> series.sessions().stream().noneMatch(slot -> slot.getStatus() == SlotStatus.OPEN
                        && !removed.contains(slot) && sessionSeries.campusDay(slot).equals(day)))
                .toList();
        if (!emptied.isEmpty()) {
            throw new BadRequestException("Keep at least one session on each day. To stop these hours, end them instead");
        }
    }

    private static void requireShorter(AvailabilityRule rule, LocalTime startTime, LocalTime endTime) {
        if (!startTime.isBefore(endTime)) {
            throw new BadRequestException("End time must be after start time");
        }
        if (startTime.isBefore(rule.getStartTime()) || endTime.isAfter(rule.getEndTime())) {
            throw new BadRequestException("Choose times inside these hours ("
                    + CampusTime.describe(rule.getStartTime(), rule.getEndTime()) + ")");
        }
        if (!onEdge(rule, startTime) || !onEdge(rule, endTime)) {
            throw new BadRequestException("Choose times on the session edges of these hours");
        }
    }

    private static boolean onEdge(AvailabilityRule rule, LocalTime time) {
        return Duration.between(rule.getStartTime(), time).toNanos() % Duration.ofMinutes(rule.getSlotMinutes()).toNanos() == 0;
    }

    private boolean outside(SlotTime slot, LocalTime startTime, LocalTime endTime) {
        LocalTime start = slot.getStartsAt().atZone(campusZone).toLocalTime();
        return start.isBefore(startTime) || !start.isBefore(endTime);
    }

    private MentorProfile findApprovedMentor(Long userId) {
        MentorProfile mentor = mentorProfileRepository.findByUser_UserId(userId).orElseThrow(SessionSeries::sessionNotFound);
        mentor.requireApproved();
        return mentor;
    }

    private MentorProfile lockApprovedMentor(Long userId) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId).orElseThrow(SessionSeries::sessionNotFound);
        mentor.requireApproved();
        return mentor;
    }
}
