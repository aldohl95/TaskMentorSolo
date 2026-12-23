package com.taskmentor.taskmentor.model;

import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.enums.MeetingMode;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.util.CheckInCode;
import jakarta.persistence.*;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "slots")
public class Slot {

    public static final Duration CHECK_IN_WINDOW = Duration.ofMinutes(15);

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

    @Column(name = "drop_in", nullable = false)
    private boolean dropIn;

    @Column(name = "check_in_code")
    private String checkInCode;

    @Column(name = "courses_only", nullable = false)
    private boolean coursesOnly;

    @Column(name = "moved_at")
    private Instant movedAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "slot_courses", joinColumns = @JoinColumn(name = "slot_id"),
            inverseJoinColumns = @JoinColumn(name = "course_id"))
    private Set<MentorCourse> listedCourses = new HashSet<>();

    protected Slot() {
    }

    public Slot(AvailabilityRule rule, Instant startsAt, Instant endsAt) {
        this.rule = rule;
        this.mentor = rule.getMentor();
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.capacity = rule.getCapacity();
        this.dropIn = rule.isDropIn();
        this.checkInCode = rule.isDropIn() ? CheckInCode.generate() : null;
        this.status = SlotStatus.OPEN;
        this.mode = rule.getMode();
        this.building = rule.getBuilding();
        this.room = rule.getRoom();
        this.meetingLink = rule.getMeetingLink();
    }

    public void limitTo(Collection<MentorCourse> courses) {
        coursesOnly = true;
        listedCourses = new HashSet<>(courses);
    }

    public void openToAnyTopic() {
        coursesOnly = false;
        listedCourses = new HashSet<>();
    }

    public boolean overlaps(Instant otherStartsAt, Instant otherEndsAt) {
        return startsAt.isBefore(otherEndsAt) && endsAt.isAfter(otherStartsAt);
    }

    public Instant getMovedAt() {
        return movedAt;
    }

    public String getCheckInCode() {
        return checkInCode;
    }

    public boolean isDropIn() {
        return dropIn;
    }

    public boolean isCoursesOnly() {
        return coursesOnly;
    }

    public List<MentorCourse> getCourses() {
        return listedCourses.stream().filter(course -> course.getStatus() == CourseStatus.APPROVED)
                .sorted(MentorCourse.BY_NAME).toList();
    }

    public boolean isPaused() {
        return coursesOnly && getCourses().isEmpty();
    }

    public boolean allows(Task task) {
        return !coursesOnly || (task != null && task.getCourse() != null && getCourses().stream()
                .anyMatch(course -> course.getCourseId().equals(task.getCourse().getCourseId())));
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
