package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.AttendanceSource;
import com.taskmentor.taskmentor.enums.AttendanceStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

@Entity
@Table(name = "attendance")
public class Attendance {

    public static final Duration ANSWER_WINDOW = Duration.ofDays(3);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "attendance_id")
    private Long attendanceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AttendanceStatus status;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Attendance() {
    }

    public static Attendance checkIn(Slot slot, StudentProfile student, Instant now) {
        Attendance attendance = new Attendance();
        attendance.slot = slot;
        attendance.student = student;
        attendance.source = AttendanceSource.CHECK_IN;
        attendance.status = AttendanceStatus.CONFIRMED;
        attendance.createdAt = now;
        return attendance;
    }

    public static Attendance waiting(Slot slot, StudentProfile student, Instant now) {
        Attendance attendance = new Attendance();
        attendance.slot = slot;
        attendance.student = student;
        attendance.source = AttendanceSource.BOOKING;
        attendance.status = AttendanceStatus.WAITING;
        attendance.createdAt = now;
        return attendance;
    }

    public void answer(AttendanceStatus answer, Long studentUserId, Instant now) {
        this.status = answer;
        this.decidedBy = studentUserId;
        this.decidedAt = now;
    }

    public void settle(AttendanceStatus decision, String reason, Long adminId, Instant now) {
        this.status = decision;
        this.reason = reason;
        this.decidedBy = adminId;
        this.decidedAt = now;
    }

    public boolean isWaitingForAdmin(Instant now) {
        return status == AttendanceStatus.DISPUTED
                || (status == AttendanceStatus.WAITING && now.isAfter(createdAt.plus(ANSWER_WINDOW)));
    }

    public Long getAttendanceId() {
        return attendanceId;
    }

    public Slot getSlot() {
        return slot;
    }

    public StudentProfile getStudent() {
        return student;
    }

    public AttendanceSource getSource() {
        return source;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }
}
