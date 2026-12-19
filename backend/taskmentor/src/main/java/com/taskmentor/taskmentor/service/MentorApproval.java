package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminMentorResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class MentorApproval {

    private final MentorProfileRepository mentorProfileRepository;

    public MentorApproval(MentorProfileRepository mentorProfileRepository) {
        this.mentorProfileRepository = mentorProfileRepository;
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

    private MentorProfile lock(Long mentorId) {
        return mentorProfileRepository.findByIdForUpdate(mentorId)
                .orElseThrow(() -> new NotFoundException("Mentor not found"));
    }

    private static AdminMentorResponse toResponse(MentorProfile mentor) {
        return new AdminMentorResponse(MentorProfileResponse.from(mentor, null), mentor.getUser().getEmail(),
                mentor.getApprovalStatus(), mentor.getRefusalReason(), mentor.getSubmittedAt());
    }
}
