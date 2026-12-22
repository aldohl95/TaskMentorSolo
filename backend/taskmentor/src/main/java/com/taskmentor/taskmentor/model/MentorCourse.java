package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.util.CourseNumber;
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
import java.util.Comparator;

@Entity
@Table(name = "mentor_courses")
public class MentorCourse {

    public static final Comparator<MentorCourse> BY_NAME =
            Comparator.comparing((MentorCourse course) -> course.getSubject().getName())
                    .thenComparing(MentorCourse::getNumber, CourseNumber.ORDER);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "course_id")
    private Long courseId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mentor_id", nullable = false)
    private MentorProfile mentor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false)
    private Subject subject;

    @Column(name = "course_number", nullable = false)
    private String number;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CourseStatus status;

    private String reason;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected MentorCourse() {
    }

    public MentorCourse(MentorProfile mentor, Subject subject, String number, Instant now) {
        this.mentor = mentor;
        this.subject = subject;
        this.number = number;
        this.status = CourseStatus.WAITING;
        this.requestedAt = now;
    }

    public Long getCourseId() {
        return courseId;
    }

    public MentorProfile getMentor() {
        return mentor;
    }

    public Subject getSubject() {
        return subject;
    }

    public String getNumber() {
        return number;
    }

    public CourseStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public static String nameOf(String subject, String number) {
        return subject + " " + number;
    }

    public String getName() {
        return nameOf(subject.getName(), number);
    }

    public void askAgain(Instant now) {
        if (status == CourseStatus.WAITING) {
            throw new ConflictException("You have already asked for this course");
        }
        if (status == CourseStatus.APPROVED) {
            throw new ConflictException("You are already approved for this course");
        }
        status = CourseStatus.WAITING;
        reason = null;
        requestedAt = now;
    }

    public void cancelRequest() {
        requireWaiting();
        status = CourseStatus.DROPPED;
    }

    public void approve(Long adminId, Instant now) {
        requireWaiting();
        status = CourseStatus.APPROVED;
        recordReview(adminId, now);
    }

    public void refuse(String why, Long adminId, Instant now) {
        requireWaiting();
        status = CourseStatus.REFUSED;
        reason = why;
        recordReview(adminId, now);
    }

    public void withdraw(String why, Long adminId, Instant now) {
        if (status != CourseStatus.DROPPED) {
            requireApproved();
        }
        status = CourseStatus.WITHDRAWN;
        reason = why;
        recordReview(adminId, now);
    }

    public void drop() {
        requireApproved();
        status = CourseStatus.DROPPED;
    }

    private void requireWaiting() {
        if (status != CourseStatus.WAITING) {
            throw new ConflictException("This request is no longer waiting");
        }
    }

    private void requireApproved() {
        if (status != CourseStatus.APPROVED) {
            throw new ConflictException("This course is not approved");
        }
    }

    private void recordReview(Long adminId, Instant now) {
        reviewedBy = adminId;
        reviewedAt = now;
    }
}
