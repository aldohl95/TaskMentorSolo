package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.HoursReportResponse;
import com.taskmentor.taskmentor.dto.HoursReportRow;
import com.taskmentor.taskmentor.enums.AttendanceSource;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import com.taskmentor.taskmentor.enums.HourLogStatus;
import com.taskmentor.taskmentor.enums.ReportRowKind;
import com.taskmentor.taskmentor.enums.ReportRowStatus;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.model.Attendance;
import com.taskmentor.taskmentor.model.HourLog;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.AttendanceRepository;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.BookingRepository.BookedCourseName;
import com.taskmentor.taskmentor.repository.HourLogRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class HoursReport {

    private static final long MAX_DAYS_APART = 365;

    private final HourLogRepository hourLogRepository;
    private final AttendanceRepository attendanceRepository;
    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final ZoneId campusZone;

    public HoursReport(HourLogRepository hourLogRepository, AttendanceRepository attendanceRepository,
                       BookingRepository bookingRepository, SlotRepository slotRepository,
                       @Value("${campus.timezone}") ZoneId campusZone) {
        this.hourLogRepository = hourLogRepository;
        this.attendanceRepository = attendanceRepository;
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public HoursReportResponse forMentor(Long userId, LocalDate from, LocalDate to) {
        Range range = range(from, to);
        return build(range, hourLogRepository.findForReportByMentorUser(userId, range.start(), range.end()));
    }

    @Transactional(readOnly = true)
    public HoursReportResponse forAdmin(Long mentorId, LocalDate from, LocalDate to) {
        Range range = range(from, to);
        return build(range, mentorId == null ? hourLogRepository.findForReport(range.start(), range.end())
                : hourLogRepository.findForReportByMentor(mentorId, range.start(), range.end()));
    }

    private Range range(LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(campusZone);
        LocalDate first = from == null ? today.withDayOfMonth(1) : from;
        LocalDate last = to == null ? today : to;
        if (first.isAfter(last)) {
            throw new BadRequestException("The start date must not be after the end date");
        }
        if (ChronoUnit.DAYS.between(first, last) > MAX_DAYS_APART) {
            throw new BadRequestException("Choose dates less than a year apart");
        }
        return new Range(first, last, first.atStartOfDay(campusZone).toInstant(),
                last.plusDays(1).atStartOfDay(campusZone).toInstant());
    }

    private HoursReportResponse build(Range range, List<HourLog> logs) {
        List<Long> slotIds = logs.stream().map(log -> log.getSlot().getSlotId()).toList();
        Map<Long, List<Attendance>> attendance = attendanceRepository.findForSlots(slotIds).stream()
                .collect(Collectors.groupingBy(row -> row.getSlot().getSlotId()));
        List<BookedCourseName> booked = bookingRepository.findBookedCourseNames(slotIds);
        Map<SlotStudent, String> courseOfStudent = booked.stream()
                .collect(Collectors.toMap(course -> new SlotStudent(course.getSlotId(), course.getStudentId()),
                        BookedCourseName::getName, (first, second) -> first));
        Map<Long, String> coursesOfSlot = booked.stream().collect(Collectors.groupingBy(BookedCourseName::getSlotId,
                Collectors.mapping(BookedCourseName::getName, Collectors.collectingAndThen(
                        Collectors.toCollection(TreeSet::new), names -> String.join(", ", names)))));
        Map<Long, String> dropInCourses = slotRepository.findWithCourses(logs.stream().map(HourLog::getSlot)
                        .filter(Slot::isDropIn).map(Slot::getSlotId).toList()).stream()
                .collect(Collectors.toMap(Slot::getSlotId, HoursReport::listedCourses));
        List<HoursReportRow> rows = new ArrayList<>();
        int studentMinutes = 0;
        int tutorMinutes = 0;
        for (HourLog log : logs) {
            Long slotId = log.getSlot().getSlotId();
            String sessionCourse = log.getSlot().isDropIn() ? dropInCourses.get(slotId) : coursesOfSlot.get(slotId);
            List<Attendance> students = attendance.getOrDefault(slotId, List.of());
            boolean sessionCounts = false;
            for (Attendance student : students) {
                ReportRowStatus status = statusOf(student.getStatus());
                boolean counted = status == ReportRowStatus.CONFIRMED || status == ReportRowStatus.ADMIN_CONFIRMED;
                sessionCounts |= counted;
                studentMinutes += counted ? log.getMinutes() : 0;
                String course = student.getSource() == AttendanceSource.CHECK_IN ? sessionCourse
                        : courseOfStudent.get(new SlotStudent(slotId, student.getStudent().getStudentId()));
                rows.add(studentRow(log, course, student, status, counted));
            }
            if (students.isEmpty()) {
                sessionCounts = log.getStatus() == HourLogStatus.ADMIN_CONFIRMED;
                rows.add(emptyRow(log, sessionCourse, sessionCounts));
            }
            if (log.getWalkIns() > 0) {
                rows.add(walkInsRow(log, sessionCourse));
            }
            tutorMinutes += sessionCounts ? log.getMinutes() : 0;
        }
        return new HoursReportResponse(range.from(), range.to(), rows, studentMinutes, tutorMinutes);
    }

    private static ReportRowStatus statusOf(AttendanceStatus status) {
        return switch (status) {
            case WAITING -> ReportRowStatus.WAITING;
            case CONFIRMED -> ReportRowStatus.CONFIRMED;
            case DISPUTED -> ReportRowStatus.DISPUTED;
            case ADMIN_CONFIRMED -> ReportRowStatus.ADMIN_CONFIRMED;
            case REJECTED -> ReportRowStatus.REJECTED;
        };
    }

    private static ReportRowStatus statusOf(HourLogStatus status) {
        return switch (status) {
            case LOGGED -> ReportRowStatus.WAITING;
            case ADMIN_CONFIRMED -> ReportRowStatus.ADMIN_CONFIRMED;
            case REJECTED -> ReportRowStatus.REJECTED;
        };
    }

    private HoursReportRow studentRow(HourLog log, String course, Attendance student, ReportRowStatus status,
                                      boolean counted) {
        return row(log, ReportRowKind.STUDENT, course, student.getStudent().getFullName(),
                student.getStudent().getCollegeId(), null, status, counted);
    }

    private HoursReportRow emptyRow(HourLog log, String course, boolean counted) {
        return row(log, log.getSlot().isDropIn() ? ReportRowKind.NO_CHECK_INS : ReportRowKind.NOBODY_CAME, course,
                null, null, null, statusOf(log.getStatus()), counted);
    }

    private HoursReportRow walkInsRow(HourLog log, String course) {
        return row(log, ReportRowKind.WALK_INS, course, null, null, log.getWalkIns(), ReportRowStatus.UNVERIFIED, false);
    }

    private HoursReportRow row(HourLog log, ReportRowKind kind, String course, String studentName, String collegeId,
                               Integer walkIns, ReportRowStatus status, boolean counted) {
        Slot slot = log.getSlot();
        return new HoursReportRow(slot.getSlotId(), kind, CampusTime.at(slot.getStartsAt(), campusZone),
                CampusTime.at(slot.getEndsAt(), campusZone), slot.getMentor().getFullName(), course, studentName,
                collegeId, log.getMinutes(), walkIns, status, counted);
    }

    private static String listedCourses(Slot dropIn) {
        return dropIn.getCourses().stream().map(MentorCourse::getName).collect(Collectors.joining(", "));
    }

    private record SlotStudent(Long slotId, Long studentId) {
    }

    private record Range(LocalDate from, LocalDate to, Instant start, Instant end) {
    }
}
