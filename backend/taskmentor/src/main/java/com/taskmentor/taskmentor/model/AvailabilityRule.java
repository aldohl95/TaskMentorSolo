package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.dto.AvailabilityRuleRequest;
import com.taskmentor.taskmentor.enums.MeetingMode;
import jakarta.persistence.*;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "availability_rules")
public class AvailabilityRule {

    public static final int DROP_IN_CAPACITY = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rule_id")
    private Long ruleId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mentor_id", nullable = false)
    private MentorProfile mentor;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_of_week", nullable = false)
    private DayOfWeek dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "slot_minutes", nullable = false)
    private int slotMinutes;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "drop_in", nullable = false)
    private boolean dropIn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MeetingMode mode;

    private String building;

    private String room;

    @Column(name = "meeting_link")
    private String meetingLink;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AvailabilityRule() {
    }

    public AvailabilityRule(MentorProfile mentor, AvailabilityRuleRequest request, Instant createdAt) {
        boolean inPerson = request.mode() == MeetingMode.IN_PERSON;
        this.mentor = mentor;
        this.dayOfWeek = request.dayOfWeek();
        this.startTime = request.startTime();
        this.endTime = request.endTime();
        this.startDate = request.startDate();
        this.endDate = request.endDate();
        this.slotMinutes = request.slotMinutes();
        this.dropIn = request.dropIn();
        this.capacity = request.dropIn() ? DROP_IN_CAPACITY : request.capacity();
        this.mode = request.mode();
        this.building = inPerson ? request.building().trim() : null;
        this.room = inPerson ? request.room().trim() : null;
        this.meetingLink = inPerson ? null : request.meetingLink();
        this.createdAt = createdAt;
    }

    public AvailabilityRule movedTo(DayOfWeek day, LocalTime start, LocalTime end, LocalDate firstDate, LocalDate lastDate,
                                    Instant now) {
        AvailabilityRule moved = new AvailabilityRule();
        moved.mentor = mentor;
        moved.dayOfWeek = day;
        moved.startTime = start;
        moved.endTime = end;
        moved.startDate = firstDate;
        moved.endDate = lastDate;
        moved.slotMinutes = slotMinutes;
        moved.capacity = capacity;
        moved.dropIn = dropIn;
        moved.mode = mode;
        moved.building = building;
        moved.room = room;
        moved.meetingLink = meetingLink;
        moved.createdAt = now;
        return moved;
    }

    public void endBefore(LocalDate date) {
        endDate = date.minusDays(1).isBefore(startDate) ? startDate : date.minusDays(1);
    }

    public Long getRuleId() {
        return ruleId;
    }

    public MentorProfile getMentor() {
        return mentor;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public int getSlotMinutes() {
        return slotMinutes;
    }

    public boolean isDropIn() {
        return dropIn;
    }

    public int getCapacity() {
        return capacity;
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
