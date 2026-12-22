package com.taskmentor.taskmentor.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "college_id_changes")
public class CollegeIdChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "change_id")
    private Long changeId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "old_id")
    private String oldId;

    @Column(name = "new_id", nullable = false)
    private String newId;

    @Column(nullable = false)
    private String reason;

    @Column(name = "changed_by")
    private Long changedBy;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected CollegeIdChange() {
    }

    public CollegeIdChange(Long studentId, String oldId, String newId, String reason, Long changedBy, Instant changedAt) {
        this.studentId = studentId;
        this.oldId = oldId;
        this.newId = newId;
        this.reason = reason;
        this.changedBy = changedBy;
        this.changedAt = changedAt;
    }

    public String getOldId() {
        return oldId;
    }

    public String getNewId() {
        return newId;
    }

    public String getReason() {
        return reason;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
