package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.SessionTopicsRequest;
import com.taskmentor.taskmentor.dto.SessionTopicsResponse;
import com.taskmentor.taskmentor.dto.UncoveredBookingsResponse;
import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.enums.SessionScope;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorCourseRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.SlotRepository.SlotTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class SessionTopics {

    private final SlotRepository slotRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final MentorCourseRepository courseRepository;
    private final SlotBookings slotBookings;
    private final SessionSeries sessionSeries;

    public SessionTopics(SlotRepository slotRepository,
                         MentorProfileRepository mentorProfileRepository,
                         MentorCourseRepository courseRepository,
                         SlotBookings slotBookings,
                         SessionSeries sessionSeries) {
        this.slotRepository = slotRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.courseRepository = courseRepository;
        this.slotBookings = slotBookings;
        this.sessionSeries = sessionSeries;
    }

    @Transactional(readOnly = true)
    public UncoveredBookingsResponse findUncovered(Long userId, Long slotId, SessionScope scope, List<Long> courseIds) {
        Instant now = Instant.now();
        MentorProfile mentor = mentorProfileRepository.findByUser_UserId(userId)
                .orElseThrow(SessionTopics::sessionNotFound);
        List<Long> slotIds = slotsToChange(mentor, slotId, scope, now);
        if (courseIds != null) {
            requireListable(mentor, courseIds, slotRepository.findCapacity(slotId));
        }
        return slotBookings.findUncovered(slotIds, courseIds, now);
    }

    @Transactional
    public SessionTopicsResponse change(Long userId, Long slotId, SessionTopicsRequest request) {
        Instant now = Instant.now();
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(SessionTopics::sessionNotFound);
        mentor.requireApproved();
        List<Long> slotIds = slotsToChange(mentor, slotId, request.scope(), now);
        Set<MentorCourse> courses = request.courseIds() == null ? null
                : requireListable(mentor, request.courseIds(), slotRepository.findCapacity(slotId));
        return slotBookings.changeTopics(slotIds, courses, new HashSet<>(request.seenBookingIds()),
                request.cancelReason(), now);
    }

    Set<MentorCourse> requireListable(MentorProfile mentor, List<Long> courseIds, int capacity) {
        if (capacity == 1) {
            throw new BadRequestException("Only group sessions can list courses");
        }
        if (courseIds.isEmpty()) {
            throw new BadRequestException("Choose at least one course");
        }
        Set<Long> wanted = new HashSet<>(courseIds);
        Set<MentorCourse> courses = new HashSet<>(courseRepository.findByMentor_MentorIdAndStatusAndCourseIdIn(
                mentor.getMentorId(), CourseStatus.APPROVED, wanted));
        if (courses.size() != wanted.size()) {
            throw new ConflictException("You can only list courses you are approved for");
        }
        return courses;
    }

    private List<Long> slotsToChange(MentorProfile mentor, Long slotId, SessionScope scope, Instant now) {
        SessionSeries.Series series = sessionSeries.around(slotId, mentor, now);
        SlotTime chosen = series.chosen();
        return SessionSeries.slotIds(sessionSeries.upcoming(series, now, slot -> switch (scope) {
            case SESSION -> slot.getSlotId().equals(slotId);
            case DAY -> sessionSeries.campusDay(slot).equals(sessionSeries.campusDay(chosen));
            case LATER -> !slot.getStartsAt().isBefore(chosen.getStartsAt());
        }));
    }

    private static NotFoundException sessionNotFound() {
        return SessionSeries.sessionNotFound();
    }
}
