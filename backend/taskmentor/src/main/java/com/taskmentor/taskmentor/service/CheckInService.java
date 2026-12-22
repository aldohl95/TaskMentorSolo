package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.CheckInResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Attendance;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.util.CheckInCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

@Service
public class CheckInService {

    private final StudentProfileRepository studentProfileRepository;
    private final SlotRepository slotRepository;
    private final BookingRepository bookingRepository;
    private final AttendanceRepository attendanceRepository;
    private final ZoneId campusZone;

    public CheckInService(StudentProfileRepository studentProfileRepository, SlotRepository slotRepository,
                          BookingRepository bookingRepository, AttendanceRepository attendanceRepository,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.studentProfileRepository = studentProfileRepository;
        this.slotRepository = slotRepository;
        this.bookingRepository = bookingRepository;
        this.attendanceRepository = attendanceRepository;
        this.campusZone = campusZone;
    }

    @Transactional
    public CheckInResponse checkIn(Long userId, String typedCode) {
        Instant now = Instant.now();
        StudentProfile student = studentProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your student profile before checking in"));
        if (student.getCollegeId() == null) {
            throw new ConflictException("Add your college ID to your profile before checking in");
        }
        Long slotId = slotRepository.findIdByCheckInCode(CheckInCode.tidy(typedCode))
                .orElseThrow(() -> new NotFoundException("No drop-in session has that code"));
        Slot slot = slotRepository.findAllByIdForUpdate(List.of(slotId)).get(0);
        Attendance attendance = attendanceRepository
                .findBySlot_SlotIdAndStudent_StudentId(slotId, student.getStudentId())
                .orElseGet(() -> attendanceRepository.save(Attendance.checkIn(requireOpen(slot, student, now), student, now)));
        return toResponse(attendance);
    }

    private Slot requireOpen(Slot slot, StudentProfile student, Instant now) {
        if (slot.getStatus() == SlotStatus.CANCELLED) {
            throw new ConflictException("This session was cancelled");
        }
        if (slot.isPaused()) {
            throw new ConflictException("This session has no courses listed, so it isn't taking check-ins");
        }
        if (slot.getMentor().getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ConflictException("This mentor is no longer available");
        }
        if (now.isBefore(slot.getStartsAt().minus(Slot.CHECK_IN_WINDOW))) {
            throw new ConflictException("Check-in opens 15 minutes before the session starts");
        }
        if (now.isAfter(slot.getEndsAt().plus(Slot.CHECK_IN_WINDOW))) {
            throw new ConflictException("Check-in for this session has closed");
        }
        Long userId = student.getUser().getUserId();
        if (slot.getMentor().getUser().getUserId().equals(userId)) {
            throw new ConflictException("You can't check in to your own session");
        }
        if (slotRepository.findTaughtOverlap(userId, slot.getStartsAt(), slot.getEndsAt()).isPresent()) {
            throw new ConflictException("You teach at that time. Cancel that session first");
        }
        if (bookingRepository.overlapsExisting(student.getStudentId(), slot.getStartsAt(), slot.getEndsAt())) {
            throw new ConflictException("You already have a booking at that time");
        }
        return slot;
    }

    private CheckInResponse toResponse(Attendance attendance) {
        Slot slot = attendance.getSlot();
        return new CheckInResponse(attendance.getAttendanceId(), slot.getSlotId(),
                slot.getStartsAt().atZone(campusZone).toOffsetDateTime(),
                slot.getEndsAt().atZone(campusZone).toOffsetDateTime(),
                slot.getMentor().getFirstName() + " " + slot.getMentor().getLastName(), attendance.getStatus());
    }
}
