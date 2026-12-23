package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminMentorResponse;
import com.taskmentor.taskmentor.dto.CancelledBookingResponse;
import com.taskmentor.taskmentor.dto.CourseResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.RemovedMentorResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Role;
import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorCourseRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MentorApproval {

    private final MentorProfileRepository mentorProfileRepository;
    private final MentorCourseRepository courseRepository;
    private final SlotBookings slotBookings;
    private final MentorNotices notices;
    private final ZoneId campusZone;

    public MentorApproval(MentorProfileRepository mentorProfileRepository,
                          MentorCourseRepository courseRepository,
                          SlotBookings slotBookings,
                          MentorNotices notices,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.mentorProfileRepository = mentorProfileRepository;
        this.courseRepository = courseRepository;
        this.slotBookings = slotBookings;
        this.notices = notices;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<AdminMentorResponse> list(ApprovalStatus status) {
        List<MentorProfile> mentors = mentorProfileRepository.findByApprovalStatusOrderBySubmittedAt(status);
        Map<Long, List<MentorCourse>> courses = coursesOf(mentors);
        return mentors.stream()
                .map(mentor -> toResponse(mentor, courses.getOrDefault(mentor.getMentorId(), List.of())))
                .toList();
    }

    @Transactional
    public AdminMentorResponse approve(Long mentorId, Standing standingSeen, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        Instant now = Instant.now();
        boolean wasWaiting = mentor.getApprovalStatus() == ApprovalStatus.WAITING;
        mentor.approve(standingSeen, adminId, now);
        if (wasWaiting) {
            notices.approved(mentor, now);
        }
        return toResponse(mentor);
    }

    @Transactional
    public AdminMentorResponse refuse(Long mentorId, String reason, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        Instant now = Instant.now();
        mentor.refuse(reason, adminId, now);
        notices.refused(mentor, now);
        return toResponse(mentor);
    }

    @Transactional
    public AdminMentorResponse changeStanding(Long mentorId, Standing standing, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        mentor.changeStanding(standing, adminId, Instant.now());
        return toResponse(mentor);
    }

    @Transactional
    public RemovedMentorResponse remove(Long mentorId, String reason, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        Instant now = Instant.now();
        mentor.remove(reason, adminId, now);
        CancelledSessions cancelled = slotBookings.cancelAllNotStarted(mentorId, now);
        notices.removed(mentor, cancelled, now);
        return new RemovedMentorResponse(toResponse(mentor), cancelled.bookings().stream()
                .map(booking -> CancelledBookingResponse.from(booking, campusZone)).toList());
    }

    @Transactional
    public AdminMentorResponse restore(Long mentorId, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        Instant now = Instant.now();
        mentor.restore(adminId, now);
        notices.restored(mentor, now);
        return toResponse(mentor);
    }

    private MentorProfile lock(Long mentorId) {
        return mentorProfileRepository.findByIdForUpdate(mentorId)
                .orElseThrow(() -> new NotFoundException("Mentor not found"));
    }

    private Map<Long, List<MentorCourse>> coursesOf(List<MentorProfile> mentors) {
        return courseRepository.findForAdmins(mentors.stream().map(MentorProfile::getMentorId).toList(), Instant.now())
                .stream()
                .sorted(MentorCourse.BY_NAME)
                .collect(Collectors.groupingBy(course -> course.getMentor().getMentorId()));
    }

    private AdminMentorResponse toResponse(MentorProfile mentor) {
        return toResponse(mentor, coursesOf(List.of(mentor)).getOrDefault(mentor.getMentorId(), List.of()));
    }

    private static AdminMentorResponse toResponse(MentorProfile mentor, List<MentorCourse> courses) {
        return new AdminMentorResponse(MentorProfileResponse.from(mentor, null), mentor.getUser().getEmail(),
                mentor.getApprovalStatus(), mentor.getRefusalReason(), mentor.getSubmittedAt(),
                courses.stream().map(CourseResponse::from).toList(), mentor.getUser().hasRole(Role.STUDENT));
    }
}
