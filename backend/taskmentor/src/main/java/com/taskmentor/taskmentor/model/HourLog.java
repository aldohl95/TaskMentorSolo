package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.HourLogStatus;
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
@Table(name = "hour_logs")
public class HourLog {

    public static final Duration LOGGING_WINDOW = Duration.ofDays(7);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "hour_log_id")
    private Long hourLogId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private Slot slot;

    @Column(nullable = false)
    private int minutes;

    @Column(name = "walk_ins", nullable = false)
    private int walkIns;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HourLogStatus status;

    private String reason;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "logged_by")
    private Long loggedBy;

    @Column(name = "logged_at", nullable = false)
    private Instant loggedAt;

    protected HourLog() {
    }

    public HourLog(Slot slot, int minutes, int walkIns, Long loggedBy, Instant loggedAt) {
        this.slot = slot;
        this.minutes = minutes;
        this.walkIns = walkIns;
        this.status = HourLogStatus.LOGGED;
        this.loggedBy = loggedBy;
        this.loggedAt = loggedAt;
    }

    public void settle(HourLogStatus decision, String reason, Long adminId, Instant now) {
        this.status = decision;
        this.reason = reason;
        this.decidedBy = adminId;
        this.decidedAt = now;
    }

    public void changeMinutes(int minutes) {
        this.minutes = minutes;
    }

    public void changeWalkIns(int walkIns) {
        this.walkIns = walkIns;
    }

    public Long getHourLogId() {
        return hourLogId;
    }

    public Slot getSlot() {
        return slot;
    }

    public int getMinutes() {
        return minutes;
    }

    public int getWalkIns() {
        return walkIns;
    }

    public HourLogStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }
}
