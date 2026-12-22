package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.MyAttendanceResponse;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.enums.HourLogChangeKind;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Attendance;
import com.taskmentor.taskmentor.model.HourLog;
import com.taskmentor.taskmentor.model.HourLogChange;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.HourLogChangeRepository;
import com.taskmentor.taskmentor.repository.HourLogRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
public class AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final HourLogRepository hourLogRepository;
    private final HourLogChangeRepository changeRepository;
    private final ZoneId campusZone;

    public AttendanceService(AttendanceRepository attendanceRepository, HourLogRepository hourLogRepository,
                             HourLogChangeRepository changeRepository, @Value("${campus.timezone}") ZoneId campusZone) {
        this.attendanceRepository = attendanceRepository;
        this.hourLogRepository = hourLogRepository;
        this.changeRepository = changeRepository;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<MyAttendanceResponse> findMine(Long userId, Instant now) {
        List<Attendance> rows = attendanceRepository.findForStudent(userId);
        Map<Long, Integer> minutes = hourLogRepository.findMinutesBySlot(
                rows.stream().map(row -> row.getSlot().getSlotId()).toList());
        return rows.stream().map(row -> toResponse(row, minutes.get(row.getSlot().getSlotId()), now)).toList();
    }

    @Transactional
    public MyAttendanceResponse answer(Long userId, Long attendanceId, AttendanceStatus answer, Instant now) {
        Long slotId = attendanceRepository.findSlotIdForStudent(attendanceId, userId)
                .orElseThrow(AttendanceService::notFound);
        HourLog log = hourLogRepository.findBySlotIdForUpdate(slotId).orElse(null);
        Attendance attendance = attendanceRepository.findById(attendanceId).orElseThrow(AttendanceService::notFound);
        if (log == null || attendance.getStatus() != AttendanceStatus.WAITING) {
            throw new ConflictException("You already answered this");
        }
        attendance.answer(answer, userId, now);
        changeRepository.save(HourLogChange.ofStudent(log, HourLogChangeKind.of(answer), attendance.getStudent(), userId, now));
        return toResponse(attendance, log.getMinutes(), now);
    }

    private MyAttendanceResponse toResponse(Attendance row, Integer minutes, Instant now) {
        Slot slot = row.getSlot();
        return new MyAttendanceResponse(row.getAttendanceId(), slot.getSlotId(),
                CampusTime.at(slot.getStartsAt(), campusZone), CampusTime.at(slot.getEndsAt(), campusZone),
                slot.getMentor().getFullName(), minutes, row.getSource(), row.getStatus(), row.isWaitingForAdmin(now),
                row.getReason());
    }

    static NotFoundException notFound() {
        return new NotFoundException("Attendance not found");
    }
}
