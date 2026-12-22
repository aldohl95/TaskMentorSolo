package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminStudentResponse;
import com.taskmentor.taskmentor.dto.CollegeIdChangeRequest;
import com.taskmentor.taskmentor.dto.CollegeIdChangeResponse;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.CollegeIdChange;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.repository.CollegeIdChangeRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;

@Service
public class AdminStudentService {

    private final StudentProfileRepository studentProfileRepository;
    private final CollegeIdChangeRepository changeRepository;
    private final ZoneId campusZone;

    public AdminStudentService(StudentProfileRepository studentProfileRepository,
                               CollegeIdChangeRepository changeRepository,
                               @Value("${campus.timezone}") ZoneId campusZone) {
        this.studentProfileRepository = studentProfileRepository;
        this.changeRepository = changeRepository;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public AdminStudentResponse findByEmail(String email) {
        return studentProfileRepository.findByWholeEmail(email.strip()).map(this::toResponse)
                .orElseThrow(() -> new NotFoundException("No student has that email"));
    }

    @Transactional
    public AdminStudentResponse changeCollegeId(Long adminId, Long studentId, CollegeIdChangeRequest request,
                                                Instant now) {
        StudentProfile student = studentProfileRepository.findByIdForUpdate(studentId)
                .orElseThrow(() -> new NotFoundException("Student profile not found"));
        String oldId = student.getCollegeId();
        student.setCollegeId(request.collegeId());
        studentProfileRepository.saveWithUniqueCollegeId(student);
        changeRepository.save(new CollegeIdChange(studentId, oldId, request.collegeId(), request.reason(), adminId, now));
        return toResponse(student);
    }

    private AdminStudentResponse toResponse(StudentProfile student) {
        return new AdminStudentResponse(student.getStudentId(), student.getFirstName(), student.getLastName(),
                student.getUser().getEmail(), student.getCollegeId(),
                changeRepository.findByStudentIdOrderByChangeId(student.getStudentId()).stream()
                        .map(change -> new CollegeIdChangeResponse(change.getOldId(), change.getNewId(),
                                change.getReason(), CampusTime.at(change.getChangedAt(), campusZone)))
                        .toList());
    }
}
