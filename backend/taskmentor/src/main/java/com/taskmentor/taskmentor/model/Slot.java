package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.enums.SlotStatus;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "slots")
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "slot_id")
    private Long slotId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private AvailabilityRule rule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mentor_id", nullable = false)
    private MentorProfile mentor;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "booked_count", nullable = false)
    private int bookedCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SlotStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeetingMode mode;

    private String building;

    private String room;

    @Column(name = "meeting_link")
    private String meetingLink;

    protected Slot() {
    }

    public Slot(AvailabilityRule rule, Instant startsAt, Instant endsAt) {
        this.rule = rule;
        this.mentor = rule.getMentor();
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = rule.getCapacity();
        this.status = SlotStatus.OPEN;
        this.mode = rule.getMode();
        this.building = rule.getBuilding();
        this.room = rule.getRoom();
        this.meetingLink = rule.getMeetingLink();
    }

    public Long getSlotId() {
        return slotId;
    }

    public AvailabilityRule getRule() {
        return rule;
    }

    public MentorProfile getMentor() {
        return mentor;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getBookedCount() {
        return bookedCount;
    }

    public SlotStatus getStatus() {
        return status;
    }

    public MeetingMode getMode() {
        return mode;
    }

    public String getBuilding() {
        return building;
    }

    public String getRoom() {
        return room;
    }

    public String getMeetingLink() {
        return meetingLink;
    }
}
