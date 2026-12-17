package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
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
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "booking_id")
    private Long bookingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "task_id")
    private Task task;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Column(name = "student_msg")
    private String studentMsg;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancelled_by")
    private CancelledBy cancelledBy;

    @Column(name = "cancel_reason")
    private String cancelReason;

    protected Booking() {
    }

    public Booking(StudentProfile student, Slot slot, Task task, String studentMsg, Instant createdAt) {
        this.student = student;
        this.slot = slot;
        this.task = task;
        this.studentMsg = studentMsg;
        this.createdAt = createdAt;
        this.status = BookingStatus.BOOKED;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public StudentProfile getStudent() {
        return student;
    }

    public Slot getSlot() {
        return slot;
    }

    public Task getTask() {
        return task;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public String getStudentMsg() {
        return studentMsg;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }

    public CancelledBy getCancelledBy() {
        return cancelledBy;
    }

    public String getCancelReason() {
        return cancelReason;
    }
}
