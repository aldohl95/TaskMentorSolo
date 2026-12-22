package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.dto.AvailabilityRuleResponse;
import com.taskmentor.taskmentor.dto.SessionCancelRequest;
import com.taskmentor.taskmentor.dto.SlotResponse;
import com.taskmentor.taskmentor.dto.TaskCourseResponse;
import com.taskmentor.taskmentor.dto.WeeklyHours;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.FieldException;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.AvailabilityRuleRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

@Service
public class AvailabilityService {

    private static final int MAX_WEEKS = 26;
    private static final String OVERLAP_CONSTRAINT = "slots_no_mentor_overlap";

    private final AvailabilityRuleRepository ruleRepository;
    private final SlotRepository slotRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final SlotBookings slotBookings;
    private final SessionTopics sessionTopics;
    private final BookingRepository bookingRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final ZoneId campusZone;

    public AvailabilityService(AvailabilityRuleRepository ruleRepository,
                               SlotRepository slotRepository,
                               MentorProfileRepository mentorProfileRepository,
                               SlotBookings slotBookings,
                               SessionTopics sessionTopics,
                               BookingRepository bookingRepository,
                               StudentProfileRepository studentProfileRepository,
                               @Value("${campus.timezone}") ZoneId campusZone) {
        this.ruleRepository = ruleRepository;
        this.slotRepository = slotRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotBookings = slotBookings;
        this.sessionTopics = sessionTopics;
        this.bookingRepository = bookingRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.campusZone = campusZone;
    }

    @Transactional
    public AvailabilityRuleResponse publish(Long userId, AvailabilityRuleRequest request) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your mentor profile before publishing availability"));
        mentor.requireApproved();
        requireValidSchedule(request);
        requireSeatsOrDropIn(request);
        requireLocation(request);

        Instant now = Instant.now();
        AvailabilityRule rule = new AvailabilityRule(mentor, request, now);
        List<Slot> slots = SlotSchedule.futureSlots(rule, campusZone, now);
        if (slots.isEmpty()) {
            throw new BadRequestException("No upcoming " + request.dayOfWeek() + " falls within those dates");
        }

        if (request.courseIds() != null) {
            Set<MentorCourse> courses = sessionTopics.requireListable(mentor, request.courseIds(), rule.getCapacity());
            slots.forEach(slot -> slot.limitTo(courses));
        }

        lockOwnStudentRow(userId);
        requireNotBooked(userId, slots, now);

        ruleRepository.save(rule);
        return new AvailabilityRuleResponse(rule.getRuleId(), toResponses(saveWithoutOverlap(slots)));
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getUpcomingSlots(Long userId) {
        Instant now = Instant.now();
        return toResponses(slotRepository.findForMentor(userId, now, now.minus(Slot.CHECK_IN_WINDOW)));
    }

    @Transactional
    public SlotResponse cancelSession(Long userId, Long slotId, SessionCancelRequest request) {
        return toResponse(slotBookings.cancelSessions(userId, List.of(slotId), request.reason(), Instant.now()).get(0));
    }

    private void lockOwnStudentRow(Long userId) {
        studentProfileRepository.findByUserIdForUpdate(userId);
    }

    private void requireNotBooked(Long userId, List<Slot> slots, Instant now) {
        for (Slot booked : bookingRepository.findBookedSlotsOf(userId, now)) {
            if (slots.stream().anyMatch(slot -> slot.getStartsAt().isBefore(booked.getEndsAt())
                    && slot.getEndsAt().isAfter(booked.getStartsAt()))) {
                throw new ConflictException("You booked a session at that time ("
                        + CampusTime.describe(booked.getStartsAt(), booked.getEndsAt(), campusZone) + "). Cancel it first, or choose other times");
            }
        }
    }

    private List<Slot> saveWithoutOverlap(List<Slot> slots) {
        try {
            return slotRepository.saveAllAndFlush(slots);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(OVERLAP_CONSTRAINT)) {
                throw new ConflictException("These times overlap slots you already published");
            }
            throw e;
        }
    }

    private static void requireValidSchedule(AvailabilityRuleRequest request) {
        if (!request.startTime().isBefore(request.endTime())) {
            throw new BadRequestException("End time must be after start time");
        }
        if (request.endDate().isBefore(request.startDate())) {
            throw new BadRequestException("End date must not be before start date");
        }
        if (request.endDate().isAfter(request.startDate().plusWeeks(MAX_WEEKS))) {
            throw new BadRequestException("A schedule can cover at most " + MAX_WEEKS + " weeks");
        }
        long windowSeconds = Duration.between(request.startTime(), request.endTime()).toSeconds();
        if (windowSeconds % (request.slotMinutes() * 60L) != 0) {
            throw new BadRequestException("The time range must divide evenly into " + request.slotMinutes() + "-minute slots");
        }
    }

    private static void requireSeatsOrDropIn(AvailabilityRuleRequest request) {
        if (request.dropIn() && request.courseIds() == null) {
            throw new BadRequestException("Drop-in sessions must list the courses they cover");
        }
        if (!request.dropIn() && request.capacity() == null) {
            throw new FieldException("capacity", "Capacity is required");
        }
    }

    private static void requireLocation(AvailabilityRuleRequest request) {
        if (request.mode() == MeetingMode.IN_PERSON && (isBlank(request.building()) || isBlank(request.room()))) {
            throw new BadRequestException("In-person slots need a building and a room");
        }
        if (request.mode() == MeetingMode.ONLINE && isBlank(request.meetingLink())) {
            throw new BadRequestException("Online slots need a meeting link");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private List<SlotResponse> toResponses(List<Slot> slots) {
        return slots.stream().map(this::toResponse).toList();
    }

    private SlotResponse toResponse(Slot slot) {
        return new SlotResponse(
                slot.getSlotId(),
                slot.getStartsAt().atZone(campusZone).toOffsetDateTime(),
                slot.getEndsAt().atZone(campusZone).toOffsetDateTime(),
                slot.getCapacity(),
                slot.getBookedCount(),
                slot.getStatus(),
                slot.getMode(),
                slot.getBuilding(),
                slot.getRoom(),
                slot.getMeetingLink(),
                slot.isDropIn(),
                slot.getCheckInCode(),
                slot.isCoursesOnly(),
                TaskCourseResponse.listedOn(slot),
                WeeklyHours.of(slot.getRule()));
    }
}
