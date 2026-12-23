package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.AdminCourseResponse;
import com.taskmentor.taskmentor.dto.CancelledBookingResponse;
import com.taskmentor.taskmentor.dto.CourseRequest;
import com.taskmentor.taskmentor.dto.CourseResponse;
import com.taskmentor.taskmentor.dto.DropCourseRequest;
import com.taskmentor.taskmentor.dto.DroppedCourseResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.OwnCourseResponse;
import com.taskmentor.taskmentor.dto.WithdrawnCourseResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Subject;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.MentorCourseRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SubjectRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class CourseService {

    private final MentorCourseRepository courseRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final SubjectRepository subjectRepository;
    private final TaskRepository taskRepository;
    private final BookingRepository bookingRepository;
    private final SlotBookings slotBookings;
    private final MentorNotices notices;
    private final ZoneId campusZone;

    public CourseService(MentorCourseRepository courseRepository,
                         MentorProfileRepository mentorProfileRepository,
                         SubjectRepository subjectRepository,
                         TaskRepository taskRepository,
                         BookingRepository bookingRepository,
                         SlotBookings slotBookings,
                         MentorNotices notices,
                         @Value("${campus.timezone}") ZoneId campusZone) {
        this.courseRepository = courseRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.subjectRepository = subjectRepository;
        this.taskRepository = taskRepository;
        this.bookingRepository = bookingRepository;
        this.slotBookings = slotBookings;
        this.notices = notices;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<OwnCourseResponse> listOwn(Long userId) {
        return courseRepository.findOwnWithUpcomingBookings(userId, Instant.now()).stream()
                .sorted(Comparator.comparing(MentorCourseRepository.OwnCourse::getCourse, MentorCourse.BY_NAME))
                .map(own -> new OwnCourseResponse(CourseResponse.from(own.getCourse()), own.getUpcomingBookings()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminCourseResponse> listRequests() {
        return courseRepository.findRequestsWithApprovedTutors().stream()
                .map(request -> {
                    MentorCourse course = request.getCourse();
                    return new AdminCourseResponse(CourseResponse.from(course),
                            MentorProfileResponse.from(course.getMentor(), null),
                            course.getMentor().getUser().getEmail(), course.getRequestedAt(), request.getApprovedTutors());
                })
                .toList();
    }

    @Transactional
    public CourseResponse ask(Long userId, CourseRequest request) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your mentor profile before asking for a course"));
        mentor.requireNotRemoved();
        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new NotFoundException("Subject not found"));
        if (subject.isRetired()) {
            throw new ConflictException("This subject isn't taking new requests");
        }
        Instant now = Instant.now();
        Optional<MentorCourse> earlier = courseRepository.findByMentor_MentorIdAndSubject_SubjectIdAndNumber(
                mentor.getMentorId(), subject.getSubjectId(), request.number());
        earlier.ifPresent(course -> course.askAgain(now));
        return CourseResponse.from(earlier.orElseGet(
                () -> courseRepository.save(new MentorCourse(mentor, subject, request.number(), now))));
    }

    @Transactional
    public void cancelRequest(Long userId, Long courseId) {
        lockOwnCourse(userId, courseId).cancelRequest();
    }

    @Transactional
    public CourseResponse approve(Long courseId, Long adminId) {
        MentorCourse course = lockCourse(courseId);
        if (course.getStatus() == CourseStatus.APPROVED) {
            return CourseResponse.from(course);
        }
        if (course.getMentor().getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ConflictException("Approve this mentor before their courses");
        }
        Instant now = Instant.now();
        course.approve(adminId, now);
        taskRepository.findByCourseIdForUpdate(courseId)
                .ifPresentOrElse(Task::show, () -> taskRepository.save(Task.tutoring(course)));
        notices.courseApproved(course, now);
        return CourseResponse.from(course);
    }

    @Transactional
    public CourseResponse refuse(Long courseId, String reason, Long adminId) {
        MentorCourse course = lockCourse(courseId);
        Instant now = Instant.now();
        course.refuse(reason, adminId, now);
        notices.courseRefused(course, now);
        return CourseResponse.from(course);
    }

    @Transactional
    public WithdrawnCourseResponse withdraw(Long courseId, String reason, Long adminId) {
        Instant now = Instant.now();
        MentorCourse course = lockCourse(courseId);
        CourseStatus before = course.getStatus();
        course.withdraw(reason, adminId, now);
        Long taskId = hideTask(courseId);
        List<Booking> cancelled = slotBookings.cancelForTask(taskId, CancelledBy.ADMIN, null, now);
        notices.courseWithdrawn(course, before, cancelled, now);
        return new WithdrawnCourseResponse(cancelled.stream()
                .map(booking -> CancelledBookingResponse.from(booking, campusZone)).toList());
    }

    @Transactional
    public DroppedCourseResponse drop(Long userId, Long courseId, DropCourseRequest request) {
        Instant now = Instant.now();
        lockOwnCourse(userId, courseId).drop();
        Long taskId = hideTask(courseId);
        String cancelReason = request.cancelReason();
        if (cancelReason == null && !request.keepBookings() && bookingRepository.countUpcomingForTask(taskId, now) > 0) {
            throw new ConflictException("Students have booked this course. Keep or cancel their bookings");
        }
        int cancelled = cancelReason == null ? 0
                : slotBookings.cancelForTask(taskId, CancelledBy.MENTOR, cancelReason, now).size();
        return new DroppedCourseResponse(cancelled, bookingRepository.countUpcomingForTask(taskId, now));
    }

    private Long hideTask(Long courseId) {
        Task task = taskRepository.findByCourseIdForUpdate(courseId)
                .orElseThrow(() -> new ConflictException("This course was never approved"));
        task.hide();
        return task.getTaskId();
    }

    private MentorCourse lockOwnCourse(Long userId, Long courseId) {
        MentorProfile mentor = mentorProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(CourseService::courseNotFound);
        MentorCourse course = courseRepository.findById(courseId)
                .filter(found -> found.getMentor().getMentorId().equals(mentor.getMentorId()))
                .orElseThrow(CourseService::courseNotFound);
        mentor.requireNotRemoved();
        return course;
    }

    private MentorCourse lockCourse(Long courseId) {
        MentorCourseRepository.Owner owner = courseRepository.findOwner(courseId)
                .orElseThrow(CourseService::courseNotFound);
        mentorProfileRepository.findByIdForUpdate(owner.getMentorId()).orElseThrow(CourseService::courseNotFound);
        subjectRepository.findByIdForUpdate(owner.getSubjectId()).orElseThrow(CourseService::courseNotFound);
        return courseRepository.findById(courseId).orElseThrow(CourseService::courseNotFound);
    }

    private static NotFoundException courseNotFound() {
        return new NotFoundException("Course not found");
    }
}
