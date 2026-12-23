package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.MentorProfileRequest;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.OwnMentorProfileResponse;
import com.taskmentor.taskmentor.dto.SaveResult;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.Role;
import com.taskmentor.taskmentor.enums.Standing;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class MentorProfileService {

    private final MentorProfileRepository mentorProfileRepository;
    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;

    public MentorProfileService(MentorProfileRepository mentorProfileRepository, UserRepository userRepository,
                                StudentProfileRepository studentProfileRepository) {
        this.mentorProfileRepository = mentorProfileRepository;
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
    }

    @Transactional
    public SaveResult<OwnMentorProfileResponse> createOrUpdateProfile(Long userId, MentorProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        Optional<MentorProfile> existing = mentorProfileRepository.findByUserIdForUpdate(userId);
        boolean approved = existing.map(found -> found.getApprovalStatus() == ApprovalStatus.APPROVED).orElse(false);
        if (user.hasRole(Role.STUDENT) && !studentProfileRepository.existsByUser_UserId(userId)) {
            throw new ConflictException("Save your student profile before applying to tutor");
        }
        if (user.hasRole(Role.STUDENT) && !approved && request.standing() != Standing.STUDENT) {
            throw new BadRequestException("Students apply to mentor as a peer");
        }
        user.addRole(Role.MENTOR);
        MentorProfile profile = existing.orElseGet(MentorProfile::new);
        profile.setUser(user);
        profile.setFirstName(request.firstName());
        profile.setLastName(request.lastName());
        profile.setBio(request.bio());
        profile.setMajor(request.major());
        profile.setGradYear(request.gradYear());
        profile.setDepartment(request.department());
        profile.setRoleTitle(request.roleTitle());
        profile.setCompany(request.company());
        profile.setYrsExp(request.yrsExp());
        profile.setIndustries(request.industries());
        profile.setExpertise(request.expertise());
        profile.setPhotoUrl(request.photoUrl());
        profile.submit(request.standing(), request.refusalReasonSeen(), Instant.now());

        return new SaveResult<>(toOwnResponse(mentorProfileRepository.save(profile)), existing.isEmpty());
    }

    public OwnMentorProfileResponse getProfileByUserId(Long userId) {
        return toOwnResponse(mentorProfileRepository.findByUser_UserId(userId)
                .orElseThrow(MentorProfileService::profileNotFound));
    }

    public MentorProfileResponse getProfileByMentorId(Long mentorId) {
        MentorProfile mentor = mentorProfileRepository.findByMentorIdAndApprovalStatus(mentorId, ApprovalStatus.APPROVED)
                .orElseThrow(MentorProfileService::profileNotFound);
        return MentorProfileResponse.withOfferedTasks(mentor);
    }

    public List<MentorProfileResponse> searchMentors(String keyword, Long subjectId, String courseNumber) {
        TutorFilter filter = TutorFilter.of(keyword, subjectId, courseNumber);
        return toResponses(mentorProfileRepository.search(filter.keyword(), filter.subjectId(), filter.courseNumber()));
    }

    public List<MentorProfileResponse> filterByIndustry(String industry) {
        return toResponses(mentorProfileRepository.findByIndustry(industry));
    }

    public List<MentorProfileResponse> filterByExpertise(String expertise) {
        return toResponses(mentorProfileRepository.findByExpertise(expertise));
    }

    private static NotFoundException profileNotFound() {
        return new NotFoundException("Mentor profile not found");
    }

    private List<MentorProfileResponse> toResponses(List<MentorProfile> profiles) {
        return profiles.stream().map(MentorProfileResponse::withOfferedTasks).toList();
    }

    private OwnMentorProfileResponse toOwnResponse(MentorProfile profile) {
        return new OwnMentorProfileResponse(MentorProfileResponse.withOfferedTasks(profile), profile.getApprovalStatus(),
                profile.getRefusalReason());
    }
}
