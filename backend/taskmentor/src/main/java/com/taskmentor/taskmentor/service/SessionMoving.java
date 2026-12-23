package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.MovePreview;
import com.taskmentor.taskmentor.dto.MoveRequest;
import com.taskmentor.taskmentor.dto.MoveResponse;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.AvailabilityRuleRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.SlotRepository.SlotTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
public class SessionMoving {

    private static final int MINUTES_PER_DAY = 24 * 60;

    private record Plan(List<SessionMove> moves, AvailabilityRule rule) {
    }

    private final SlotRepository slotRepository;
    private final AvailabilityRuleRepository ruleRepository;
    private final BookingRepository bookingRepository;
    private final SlotBookings slotBookings;
    private final SessionSeries sessionSeries;
    private final MentorTimes mentorTimes;
    private final BookingPolicy policy;
    private final ZoneId campusZone;

    public SessionMoving(SlotRepository slotRepository,
                         AvailabilityRuleRepository ruleRepository,
                         BookingRepository bookingRepository,
                         SlotBookings slotBookings,
                         SessionSeries sessionSeries,
                         MentorTimes mentorTimes,
                         BookingPolicy policy,
                         @Value("${campus.timezone}") ZoneId campusZone) {
        this.slotRepository = slotRepository;
        this.ruleRepository = ruleRepository;
        this.bookingRepository = bookingRepository;
        this.slotBookings = slotBookings;
        this.sessionSeries = sessionSeries;
        this.mentorTimes = mentorTimes;
        this.policy = policy;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public MovePreview preview(Long userId, Long slotId, MoveTarget target) {
        Instant now = Instant.now();
        MentorProfile mentor = sessionSeries.approvedMentor(userId);
        List<SessionMove> moves = plan(mentor, slotId, target, now).moves();
        List<SessionMove> moving = movable(moves, now);
        mentorTimes.requireNotBooked(userId, SessionMove.newSpans(moving), now);
        mentorTimes.requireNoOverlap(mentor.getMentorId(), SessionMove.newSpans(moving), SessionMove.ids(moves));
        List<Long> movingIds = SessionMove.ids(moving);
        return new MovePreview(movingIds,
                SessionMove.ids(moves.stream().filter(move -> !movingIds.contains(move.slotId())).toList()),
                bookingRepository.findBookedIds(movingIds));
    }

    @Transactional
    public MoveResponse move(Long userId, Long slotId, MoveRequest request) {
        Instant now = Instant.now();
        MoveTarget target = request.target();
        Plan plan = plan(sessionSeries.lockApprovedMentor(userId), slotId, target, now);
        mentorTimes.lockOwnStudentRow(userId);
        mentorTimes.requireNotBooked(userId, SessionMove.newSpans(movable(plan.moves(), now)), now);
        List<SessionMove> moved = mentorTimes.withoutOverlap(() -> slotBookings.moveSessionsOutsideNotice(plan.moves(),
                Set.copyOf(request.seenBookingIds()), now));

        slotRepository.moveToRule(SessionMove.ids(moved), ruleRepository.save(weeklyHoursFor(plan.rule(), moved, target, now)));
        if (target.weekly()) {
            plan.rule().endBefore(moved.stream().map(move -> campusDate(move.oldStartsAt()))
                    .min(Comparator.naturalOrder()).orElseThrow());
        }
        return new MoveResponse(moved.size(), plan.moves().size() - moved.size(),
                bookingRepository.findBookedIds(SessionMove.ids(moved)).size());
    }

    private List<SessionMove> movable(List<SessionMove> moves, Instant now) {
        List<SessionMove> moving = moves.stream()
                .filter(move -> policy.canMove(move.oldStartsAt(), move.newStartsAt(), now)).toList();
        if (moving.isEmpty()) {
            throw new ConflictException(policy.tooLateToMove());
        }
        return moving;
    }

    private Plan plan(MentorProfile mentor, Long slotId, MoveTarget target, Instant now) {
        SessionSeries.Series series = sessionSeries.around(slotId, mentor, now);
        LocalDate day = sessionSeries.campusDay(series.chosen());
        List<SlotTime> sessions = sessionSeries.upcoming(series, now, slot -> switch (target.scope()) {
            case SESSION -> slot.getSlotId().equals(slotId);
            case DAY -> sessionSeries.campusDay(slot).equals(day);
            case LATER -> !sessionSeries.campusDay(slot).isBefore(day);
        });
        AvailabilityRule rule = slotRepository.getReferenceById(slotId).getRule();
        int length = rule.getSlotMinutes();
        int chosenMinute = minuteOfDay(series.chosen().getStartsAt());

        List<SessionMove> moves = sessions.stream().map(slot -> {
            int newMinute = minuteOfDay(target.startTime()) + minuteOfDay(slot.getStartsAt()) - chosenMinute;
            if (newMinute < 0 || newMinute + length >= MINUTES_PER_DAY) {
                throw new BadRequestException("These times would run past midnight. Choose another start time");
            }
            LocalDate newDate = target.dateFor(campusDate(slot.getStartsAt()));
            Instant startsAt = ZonedDateTime.of(newDate, LocalTime.MIN.plusMinutes(newMinute), campusZone).toInstant();
            return new SessionMove(slot.getSlotId(), slot.getStartsAt(), startsAt, startsAt.plus(Duration.ofMinutes(length)));
        }).toList();
        if (moves.stream().anyMatch(move -> !move.newStartsAt().isAfter(now))) {
            throw new BadRequestException(target.weekly()
                    ? "That day has already passed this week. Move from a later week's session instead"
                    : "Choose a time in the future");
        }
        return new Plan(moves, rule);
    }

    private AvailabilityRule weeklyHoursFor(AvailabilityRule rule, List<SessionMove> moved, MoveTarget target, Instant now) {
        List<ZonedDateTime> starts = moved.stream().map(move -> move.newStartsAt().atZone(campusZone)).toList();
        LocalTime first = starts.stream().map(ZonedDateTime::toLocalTime).min(Comparator.naturalOrder()).orElseThrow();
        LocalTime last = starts.stream().map(ZonedDateTime::toLocalTime).max(Comparator.naturalOrder()).orElseThrow();
        LocalDate firstDate = starts.stream().map(ZonedDateTime::toLocalDate).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate lastDate = starts.stream().map(ZonedDateTime::toLocalDate).max(Comparator.naturalOrder()).orElseThrow();
        return rule.movedTo(target.day(), first, last.plusMinutes(rule.getSlotMinutes()), firstDate, lastDate, now);
    }

    private int minuteOfDay(Instant instant) {
        return minuteOfDay(instant.atZone(campusZone).toLocalTime());
    }

    private static int minuteOfDay(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    private LocalDate campusDate(Instant instant) {
        return instant.atZone(campusZone).toLocalDate();
    }
}
