package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AttendeeResponse;
import com.taskmentor.taskmentor.dto.BookedStudentResponse;
import com.taskmentor.taskmentor.dto.HourLogChangeResponse;
import com.taskmentor.taskmentor.dto.HourLogResponse;
import com.taskmentor.taskmentor.dto.LogHoursRequest;
import com.taskmentor.taskmentor.dto.LoggableSessionResponse;
import com.taskmentor.taskmentor.enums.AttendanceSource;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.enums.Category;
import com.taskmentor.taskmentor.enums.HourLogChangeKind;
import com.taskmentor.taskmentor.enums.HourLogStatus;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Attendance;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.HourLog;
import com.taskmentor.taskmentor.model.HourLogChange;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.HourLogChangeRepository;
import com.taskmentor.taskmentor.repository.HourLogRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class HourLogService {

    private static final Set<AttendanceStatus> CONFIRMED = EnumSet.of(AttendanceStatus.CONFIRMED,
            AttendanceStatus.ADMIN_CONFIRMED);

    private final MentorProfileRepository mentorProfileRepository;
    private final SlotRepository slotRepository;
    private final BookingRepository bookingRepository;
    private final AttendanceRepository attendanceRepository;
    private final HourLogRepository hourLogRepository;
    private final HourLogChangeRepository changeRepository;
    private final ZoneId campusZone;

    public HourLogService(MentorProfileRepository mentorProfileRepository, SlotRepository slotRepository,
                          BookingRepository bookingRepository, AttendanceRepository attendanceRepository,
                          HourLogRepository hourLogRepository, HourLogChangeRepository changeRepository,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotRepository = slotRepository;
        this.bookingRepository = bookingRepository;
        this.attendanceRepository = attendanceRepository;
        this.hourLogRepository = hourLogRepository;
        this.changeRepository = changeRepository;
        this.campusZone = campusZone;
    }

    @Transactional
    public HourLogResponse log(Long userId, Long slotId, LogHoursRequest request, Instant now) {
        Slot slot = lockOwnSlot(userId, slotId);
        requireLoggable(slot, now);
        if (hourLogRepository.existsBySlot_SlotId(slotId)) {
            throw new ConflictException("You already logged this session. Change the log instead");
        }
        Map<Long, Booking> tutoring = tutoringBookings(slotId);
        if (tutoring.isEmpty() && !slot.isDropIn()) {
            throw new ConflictException("Only tutoring sessions that were booked can be logged");
        }
        requireMinutes(slot, request.minutes());
        int walkIns = walkIns(slot, request.walkIns());
        Set<StudentProfile> present = presentStudents(tutoring, request.presentBookingIds());
        HourLog log = hourLogRepository.saveAndFlush(new HourLog(slot, request.minutes(), walkIns, userId, now));
        changeRepository.save(HourLogChange.ofValue(log, HourLogChangeKind.LOGGED, null, log.getMinutes(), userId, now));
        if (walkIns > 0) {
            changeRepository.save(HourLogChange.ofValue(log, HourLogChangeKind.WALK_INS, null, walkIns, userId, now));
        }
        for (StudentProfile student : present) {
            attendanceRepository.save(Attendance.waiting(slot, student, now));
            changeRepository.save(HourLogChange.ofStudent(log, HourLogChangeKind.ADDED, student, userId, now));
        }
        return toResponse(log, tutoring.values());
    }

    @Transactional(readOnly = true)
    public List<LoggableSessionResponse> findLoggable(Long userId, Instant now) {
        List<Slot> slots = slotRepository.findLoggable(userId, now, now.minus(HourLog.LOGGING_WINDOW));
        List<Long> slotIds = slots.stream().map(Slot::getSlotId).toList();
        Map<Long, List<Booking>> bookings = bookingRepository.findActiveForSlots(slotIds).stream()
                .filter(HourLogService::isTutoring)
                .collect(Collectors.groupingBy(booking -> booking.getSlot().getSlotId()));
        Map<Long, HourLog> logs = hourLogRepository.findBySlot_SlotIdIn(slotIds).stream()
                .collect(Collectors.toMap(log -> log.getSlot().getSlotId(), Function.identity()));
        Map<Long, List<Attendance>> attendance = attendanceRepository.findForSlots(slotIds).stream()
                .collect(Collectors.groupingBy(row -> row.getSlot().getSlotId()));
        Map<Long, List<HourLogChange>> changes = changeRepository.findForLogs(
                        logs.values().stream().map(HourLog::getHourLogId).toList()).stream()
                .collect(Collectors.groupingBy(HourLogChange::getHourLogId));
        return slots.stream().map(slot -> {
            List<Booking> booked = bookings.getOrDefault(slot.getSlotId(), List.of());
            List<Attendance> rows = attendance.getOrDefault(slot.getSlotId(), List.of());
            HourLog log = logs.get(slot.getSlotId());
            Instant closesAt = slot.getEndsAt().plus(HourLog.LOGGING_WINDOW);
            return new LoggableSessionResponse(slot.getSlotId(), campus(slot.getStartsAt()), campus(slot.getEndsAt()),
                    slot.isDropIn(), Duration.between(slot.getStartsAt(), slot.getEndsAt()).toMinutes(),
                    campus(closesAt), !now.isAfter(closesAt),
                    booked.stream().map(booking -> new BookedStudentResponse(booking.getBookingId(),
                            booking.getStudent().getFullName())).toList(),
                    rows.stream().filter(row -> row.getSource() == AttendanceSource.CHECK_IN)
                            .map(row -> toAttendee(row, Map.of())).toList(),
                    log == null ? null : toResponse(log, booked, rows,
                            changes.getOrDefault(log.getHourLogId(), List.of())));
        }).toList();
    }

    @Transactional
    public HourLogResponse change(Long userId, Long slotId, LogHoursRequest request, Instant now) {
        Slot slot = lockOwnSlot(userId, slotId);
        Map<Long, Booking> tutoring = tutoringBookings(slotId);
        HourLog log = hourLogRepository.findBySlotIdForUpdate(slotId)
                .orElseThrow(() -> new NotFoundException("This session hasn't been logged yet"));
        if (log.getStatus() != HourLogStatus.LOGGED) {
            throw new ConflictException("An admin has settled this session, so its log is fixed");
        }
        requireLoggable(slot, now);
        requireMinutes(slot, request.minutes());
        int walkIns = walkIns(slot, request.walkIns());
        Set<StudentProfile> present = presentStudents(tutoring, request.presentBookingIds());
        List<Attendance> marked = attendanceRepository.findForSlots(List.of(slotId)).stream()
                .filter(attendance -> attendance.getSource() == AttendanceSource.BOOKING).toList();
        Set<Long> alreadyMarked = marked.stream().map(attendance -> attendance.getStudent().getStudentId())
                .collect(Collectors.toSet());
        Set<Long> stillPresent = present.stream().map(StudentProfile::getStudentId).collect(Collectors.toSet());
        requireChangeable(marked, log.getMinutes() != request.minutes(), !alreadyMarked.containsAll(stillPresent),
                stillPresent);
        if (log.getMinutes() != request.minutes()) {
            changeRepository.save(HourLogChange.ofValue(log, HourLogChangeKind.MINUTES, log.getMinutes(),
                    request.minutes(), userId, now));
            log.changeMinutes(request.minutes());
        }
        if (log.getWalkIns() != walkIns) {
            changeRepository.save(HourLogChange.ofValue(log, HourLogChangeKind.WALK_INS, log.getWalkIns(), walkIns,
                    userId, now));
            log.changeWalkIns(walkIns);
        }
        for (StudentProfile student : present) {
            if (!alreadyMarked.contains(student.getStudentId())) {
                attendanceRepository.save(Attendance.waiting(slot, student, now));
                changeRepository.save(HourLogChange.ofStudent(log, HourLogChangeKind.ADDED, student, userId, now));
            }
        }
        for (Attendance attendance : marked) {
            if (!stillPresent.contains(attendance.getStudent().getStudentId())) {
                attendanceRepository.delete(attendance);
                changeRepository.save(HourLogChange.ofStudent(log, HourLogChangeKind.REMOVED, attendance.getStudent(),
                        userId, now));
            }
        }
        attendanceRepository.flush();
        return toResponse(log, tutoring.values());
    }

    private static void requireChangeable(List<Attendance> marked, boolean minutesChange, boolean adding,
                                          Set<Long> stillPresent) {
        boolean confirmed = marked.stream().anyMatch(attendance -> CONFIRMED.contains(attendance.getStatus()));
        if (confirmed && minutesChange) {
            throw new ConflictException("A student has confirmed this log, so the minutes are fixed");
        }
        if (confirmed && adding) {
            throw new ConflictException("A student has confirmed this log, so nobody can be added");
        }
        for (Attendance attendance : marked) {
            if (!stillPresent.contains(attendance.getStudent().getStudentId())
                    && attendance.getStatus() != AttendanceStatus.WAITING) {
                String name = attendance.getStudent().getFullName();
                throw new ConflictException(switch (attendance.getStatus()) {
                    case CONFIRMED, ADMIN_CONFIRMED -> name + " has already confirmed, so they stay on the log";
                    case DISPUTED -> name + " said they weren't there, so an admin will decide";
                    case WAITING, REJECTED -> "An admin has settled " + name + "'s row, so it stays on the log";
                });
            }
        }
    }

    private Slot lockOwnSlot(Long userId, Long slotId) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId).orElseThrow(HourLogService::sessionNotFound);
        return slotRepository.findAllByIdForUpdate(List.of(slotId)).stream()
                .filter(slot -> slot.getMentor().getMentorId().equals(mentor.getMentorId()))
                .findFirst().orElseThrow(HourLogService::sessionNotFound);
    }

    private static void requireLoggable(Slot slot, Instant now) {
        if (slot.getStatus() == SlotStatus.CANCELLED) {
            throw new ConflictException("This session was cancelled");
        }
        if (now.isBefore(slot.getEndsAt())) {
            throw new ConflictException("You can log a session once it has ended");
        }
        if (now.isAfter(slot.getEndsAt().plus(HourLog.LOGGING_WINDOW))) {
            throw new ConflictException("Logging closes " + HourLog.LOGGING_WINDOW.toDays() + " days after a session ends");
        }
    }

    private static void requireMinutes(Slot slot, Integer minutes) {
        long length = Duration.between(slot.getStartsAt(), slot.getEndsAt()).toMinutes();
        if (minutes == null || minutes < 1 || minutes > length) {
            throw new BadRequestException("Minutes must be from 1 to " + length);
        }
    }

    private static int walkIns(Slot slot, Integer walkIns) {
        if (walkIns == null || walkIns == 0) {
            return 0;
        }
        if (!slot.isDropIn()) {
            throw new BadRequestException("Walk-ins are counted only at drop-ins");
        }
        if (walkIns < 0) {
            throw new BadRequestException("Walk-ins can't be negative");
        }
        return walkIns;
    }

    private static Set<StudentProfile> presentStudents(Map<Long, Booking> tutoring, List<Long> bookingIds) {
        List<Long> present = Objects.requireNonNullElse(bookingIds, List.of());
        if (!tutoring.keySet().containsAll(present)) {
            throw new BadRequestException("Only students who booked tutoring in this session can be marked present");
        }
        return present.stream().map(bookingId -> tutoring.get(bookingId).getStudent())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Map<Long, Booking> tutoringBookings(Long slotId) {
        return bookingRepository.findActiveForSlots(List.of(slotId)).stream().filter(HourLogService::isTutoring)
                .collect(Collectors.toMap(Booking::getBookingId, Function.identity()));
    }

    private static boolean isTutoring(Booking booking) {
        return booking.getTask() != null && booking.getTask().getCategory() == Category.TUTORING;
    }

    private HourLogResponse toResponse(HourLog log, Collection<Booking> bookings) {
        return toResponse(log, bookings, attendanceRepository.findForSlots(List.of(log.getSlot().getSlotId())),
                changeRepository.findForLogs(List.of(log.getHourLogId())));
    }

    private HourLogResponse toResponse(HourLog log, Collection<Booking> bookings, List<Attendance> attendance,
                                       List<HourLogChange> changes) {
        Map<Long, Long> bookingByStudent = bookings.stream()
                .collect(Collectors.toMap(booking -> booking.getStudent().getStudentId(), Booking::getBookingId));
        return new HourLogResponse(log.getHourLogId(), log.getSlot().getSlotId(), log.getMinutes(), log.getWalkIns(),
                log.getStatus(), log.getReason(),
                attendance.stream().map(row -> toAttendee(row, bookingByStudent)).toList(),
                changes.stream().map(change -> new HourLogChangeResponse(change.getKind(),
                        change.getStudent() == null ? null : change.getStudent().getFullName(), change.getOldValue(),
                        change.getNewValue(), campus(change.getChangedAt()))).toList());
    }

    private static AttendeeResponse toAttendee(Attendance row, Map<Long, Long> bookingByStudent) {
        return new AttendeeResponse(row.getAttendanceId(), bookingByStudent.get(row.getStudent().getStudentId()),
                row.getStudent().getFullName(), row.getSource(), row.getStatus(), row.getReason());
    }

    private OffsetDateTime campus(Instant instant) {
        return CampusTime.at(instant, campusZone);
    }

    private static NotFoundException sessionNotFound() {
        return new NotFoundException("Session not found");
    }
}
