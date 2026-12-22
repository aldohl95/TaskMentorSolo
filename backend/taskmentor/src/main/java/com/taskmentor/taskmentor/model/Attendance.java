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

import java.time.Instant;

@Entity
@Table(name = "attendance")
public class Attendance {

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

    public Long getAttendanceId() {
        return attendanceId;
    }

    public Slot getSlot() {
        return slot;
    }

    public AttendanceStatus getStatus() {
        return status;
    }
}
