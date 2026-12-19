package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminMentorResponse;
import com.taskmentor.taskmentor.dto.CancelledBookingResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.RemovedMentorResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@Service
public class MentorApproval {

    private final MentorProfileRepository mentorProfileRepository;
    private final SlotBookings slotBookings;
    private final ZoneId campusZone;

    public MentorApproval(MentorProfileRepository mentorProfileRepository, SlotBookings slotBookings,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotBookings = slotBookings;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<AdminMentorResponse> list(ApprovalStatus status) {
        return mentorProfileRepository.findByApprovalStatusOrderBySubmittedAt(status).stream()
                .map(MentorApproval::toResponse)
                .toList();
    }

    @Transactional
    public AdminMentorResponse approve(Long mentorId, Standing standingSeen, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        mentor.approve(standingSeen, adminId, Instant.now());
        return toResponse(mentor);
    }

    @Transactional
    public AdminMentorResponse refuse(Long mentorId, String reason, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        mentor.refuse(reason, adminId, Instant.now());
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
        List<Booking> cancelled = slotBookings.cancelAllNotStarted(mentorId, now);
        return new RemovedMentorResponse(toResponse(mentor), cancelled.stream().map(this::toContact).toList());
    }

    @Transactional
    public AdminMentorResponse restore(Long mentorId, Long adminId) {
        MentorProfile mentor = lock(mentorId);
        mentor.restore(adminId, Instant.now());
        return toResponse(mentor);
    }

    private MentorProfile lock(Long mentorId) {
        return mentorProfileRepository.findByIdForUpdate(mentorId)
                .orElseThrow(() -> new NotFoundException("Mentor not found"));
    }

    private CancelledBookingResponse toContact(Booking booking) {
        return new CancelledBookingResponse(
                booking.getBookingId(),
                booking.getStudent().getFirstName(),
                booking.getStudent().getLastName(),
                booking.getStudent().getUser().getEmail(),
                booking.getSlot().getStartsAt().atZone(campusZone).toOffsetDateTime(),
                booking.getSlot().getEndsAt().atZone(campusZone).toOffsetDateTime());
    }

    private static AdminMentorResponse toResponse(MentorProfile mentor) {
        return new AdminMentorResponse(MentorProfileResponse.from(mentor, null), mentor.getUser().getEmail(),
                mentor.getApprovalStatus(), mentor.getRefusalReason(), mentor.getSubmittedAt());
    }
}
