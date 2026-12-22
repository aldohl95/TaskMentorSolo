package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.HourLogChangeKind;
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
@Table(name = "hour_log_changes")
public class HourLogChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "change_id")
    private Long changeId;

    @Column(name = "hour_log_id", nullable = false)
    private Long hourLogId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HourLogChangeKind kind;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id")
    private StudentProfile student;

    @Column(name = "old_value")
    private Integer oldValue;

    @Column(name = "new_value")
    private Integer newValue;

    @Column(name = "changed_by")
    private Long changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected HourLogChange() {
    }

    private HourLogChange(HourLog log, HourLogChangeKind kind, StudentProfile student, Integer oldValue,
                          Integer newValue, Long changedBy, Instant changedAt) {
        this.hourLogId = log.getHourLogId();
        this.kind = kind;
        this.student = student;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    public static HourLogChange ofValue(HourLog log, HourLogChangeKind kind, Integer oldValue, Integer newValue,
                                        Long changedBy, Instant changedAt) {
        return new HourLogChange(log, kind, null, oldValue, newValue, changedBy, changedAt);
    }

    public static HourLogChange ofStudent(HourLog log, HourLogChangeKind kind, StudentProfile student,
                                          Long changedBy, Instant changedAt) {
        return new HourLogChange(log, kind, student, null, null, changedBy, changedAt);
    }

    public Long getHourLogId() {
        return hourLogId;
    }

    public HourLogChangeKind getKind() {
        return kind;
    }

    public StudentProfile getStudent() {
        return student;
    }

    public Integer getOldValue() {
        return oldValue;
    }

    public Integer getNewValue() {
        return newValue;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
