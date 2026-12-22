package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.OwnStudentProfileResponse;
import com.taskmentor.taskmentor.dto.SaveResult;
import com.taskmentor.taskmentor.dto.StudentProfileRequest;
import com.taskmentor.taskmentor.dto.StudentProfileResponse;
import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.Role;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.model.User;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.UserRepository;
import com.taskmentor.taskmentor.security.AuthUser;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

@Service
public class StudentProfileService {

    private static final String COLLEGE_ID_CONSTRAINT = "students_college_id_key";

    private final StudentProfileRepository studentProfileRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final AttendanceRepository attendanceRepository;

    public StudentProfileService(StudentProfileRepository studentProfileRepository,
                                 UserRepository userRepository,
                                 BookingRepository bookingRepository,
                                 AttendanceRepository attendanceRepository) {
        this.studentProfileRepository = studentProfileRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.attendanceRepository = attendanceRepository;
    }

    @Transactional
    public SaveResult<OwnStudentProfileResponse> createOrUpdateProfile(Long userId, StudentProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));

        Optional<StudentProfile> existing = studentProfileRepository.findByUserIdForUpdate(userId);
        StudentProfile profile = existing.orElseGet(StudentProfile::new);

        profile.setUser(user);
        profile.setFirstName(request.getFirstName());
        profile.setLastName(request.getLastName());
        profile.setBio(request.getBio());
        profile.setMajor(request.getMajor());
        profile.setGradYear(request.getGradYear());
        profile.setInterests(request.getInterests());
        boolean changingId = existing.isPresent() && !Objects.equals(profile.getCollegeId(), request.getCollegeId());
        if (changingId && attendanceRepository.hasConfirmed(profile.getStudentId())) {
            throw new ConflictException("Your college ID is on confirmed hours. Ask an admin to change it");
        }
        profile.setCollegeId(request.getCollegeId());

        try {
            profile = studentProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException e) {
            if (String.valueOf(e.getMostSpecificCause().getMessage()).contains(COLLEGE_ID_CONSTRAINT)) {
                throw collegeIdTaken();
            }
            throw e;
        }

        return new SaveResult<>(toOwnResponse(profile), existing.isEmpty());
    }

    public OwnStudentProfileResponse getProfileByUserId(Long userId) {
        StudentProfile profile = studentProfileRepository.findByUser_UserId(userId)
                .orElseThrow(() -> new NotFoundException("Student profile not found"));
        return toOwnResponse(profile);
    }

    @Transactional(readOnly = true)
    public StudentProfileResponse getProfileByStudentId(Long studentId, AuthUser viewer) {
        StudentProfile profile = studentProfileRepository.findById(studentId)
                .orElseThrow(() -> new NotFoundException("Student profile not found"));

        boolean isOwner = profile.getUser().getUserId().equals(viewer.userId());
        boolean isBookedMentor = viewer.hasRole(Role.MENTOR)
                && bookingRepository.existsBySlot_Mentor_User_UserIdAndStudent_StudentIdAndStatus(
                        viewer.userId(), studentId, BookingStatus.BOOKED);

        if (!isOwner && !isBookedMentor) {
            throw new NotFoundException("Student profile not found");
        }
        return mapToResponse(profile);
    }

    private static ConflictException collegeIdTaken() {
        return new ConflictException("Another student already has that college ID");
    }

    private OwnStudentProfileResponse toOwnResponse(StudentProfile profile) {
        return new OwnStudentProfileResponse(mapToResponse(profile), profile.getCollegeId());
    }

    private StudentProfileResponse mapToResponse(StudentProfile profile) {
        return new StudentProfileResponse(
                profile.getStudentId(),
                profile.getUser().getUserId(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getBio(),
                profile.getMajor(),
                profile.getGradYear(),
                profile.getInterests()
        );
    }
}
