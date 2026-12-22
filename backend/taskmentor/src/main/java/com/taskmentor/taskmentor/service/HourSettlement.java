package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminAttendanceResponse;
import com.taskmentor.taskmentor.dto.AdminSessionResponse;
import com.taskmentor.taskmentor.dto.ToSettleResponse;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.enums.HourLogChangeKind;
import com.taskmentor.taskmentor.enums.HourLogStatus;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Attendance;
import com.taskmentor.taskmentor.model.HourLog;
import com.taskmentor.taskmentor.model.HourLogChange;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.HourLogChangeRepository;
import com.taskmentor.taskmentor.repository.HourLogRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

@Service
public class HourSettlement {

    private final AttendanceRepository attendanceRepository;
    private final HourLogRepository hourLogRepository;
    private final HourLogChangeRepository changeRepository;
    private final SlotRepository slotRepository;
    private final ZoneId campusZone;

    public HourSettlement(AttendanceRepository attendanceRepository, HourLogRepository hourLogRepository,
                          HourLogChangeRepository changeRepository, SlotRepository slotRepository,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.slotRepository = slotRepository;
        this.attendanceRepository = attendanceRepository;
        this.hourLogRepository = hourLogRepository;
        this.changeRepository = changeRepository;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public ToSettleResponse findToSettle(Instant now) {
        List<Attendance> rows = attendanceRepository.findWaitingForAdmin(now.minus(Attendance.ANSWER_WINDOW));
        Map<Long, Integer> minutes = hourLogRepository.findMinutesBySlot(
                rows.stream().map(row -> row.getSlot().getSlotId()).toList());
        return new ToSettleResponse(
                rows.stream().map(row -> toResponse(row, minutes.get(row.getSlot().getSlotId()))).toList(),
                hourLogRepository.findNobodyCame(now.minus(Slot.CHECK_IN_WINDOW)).stream().map(this::toResponse).toList());
    }

    @Transactional
    public AdminAttendanceResponse settleRow(Long adminId, Long attendanceId, AttendanceStatus decision, String reason,
                                             Instant now) {
        Long slotId = attendanceRepository.findSlotId(attendanceId)
                .orElseThrow(AttendanceService::notFound);
        HourLog log = hourLogRepository.findBySlotIdForUpdate(slotId).orElse(null);
        Attendance row = attendanceRepository.findById(attendanceId).orElseThrow(AttendanceService::notFound);
        if (log == null || !row.isWaitingForAdmin(now)) {
            throw new ConflictException(switch (row.getStatus()) {
                case WAITING -> "This row is still waiting for the student";
                case CONFIRMED -> "The student already confirmed this row";
                case DISPUTED, ADMIN_CONFIRMED, REJECTED -> "This row is already settled";
            });
        }
        row.settle(decision, reason, adminId, now);
        changeRepository.save(HourLogChange.ofStudent(log, HourLogChangeKind.of(decision), row.getStudent(), adminId, now));
        return toResponse(row, log.getMinutes());
    }

    @Transactional
    public AdminSessionResponse settleSession(Long adminId, Long hourLogId, HourLogStatus decision, String reason,
                                              Instant now) {
        Long slotId = hourLogRepository.findSlotId(hourLogId)
                .orElseThrow(HourSettlement::logNotFound);
        Slot slot = slotRepository.findAllByIdForUpdate(List.of(slotId)).stream().findFirst()
                .orElseThrow(HourSettlement::logNotFound);
        HourLog log = hourLogRepository.findBySlotIdForUpdate(slotId).orElseThrow(HourSettlement::logNotFound);
        if (log.getStatus() != HourLogStatus.LOGGED) {
            throw new ConflictException("This session is already settled");
        }
        if (slot.isDropIn() && !now.isAfter(slot.getEndsAt().plus(Slot.CHECK_IN_WINDOW))) {
            throw new ConflictException("Check-in is still open for this session");
        }
        if (attendanceRepository.existsBySlot_SlotId(slotId)) {
            throw new ConflictException("Students came to this session. Settle their rows instead");
        }
        log.settle(decision, reason, adminId, now);
        changeRepository.save(HourLogChange.ofValue(log, HourLogChangeKind.of(decision), null, null, adminId, now));
        return toResponse(log);
    }

    private AdminAttendanceResponse toResponse(Attendance row, Integer minutes) {
        Slot slot = row.getSlot();
        return new AdminAttendanceResponse(row.getAttendanceId(), slot.getSlotId(), campus(slot.getStartsAt()),
                campus(slot.getEndsAt()), slot.getMentor().getFullName(), row.getStudent().getFullName(),
                row.getStudent().getCollegeId(), minutes, row.getStatus(), row.getReason());
    }

    private AdminSessionResponse toResponse(HourLog log) {
        Slot slot = log.getSlot();
        return new AdminSessionResponse(log.getHourLogId(), slot.getSlotId(), campus(slot.getStartsAt()),
                campus(slot.getEndsAt()), slot.getMentor().getFullName(), slot.isDropIn(), log.getMinutes(), log.getWalkIns(),
                log.getStatus(), log.getReason());
    }

    private OffsetDateTime campus(Instant instant) {
        return CampusTime.at(instant, campusZone);
    }

    private static NotFoundException logNotFound() {
        return new NotFoundException("Hours log not found");
    }
}
