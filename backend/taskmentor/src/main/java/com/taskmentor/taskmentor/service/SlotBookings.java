package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.dto.SessionChangePreview;
import com.taskmentor.taskmentor.dto.SessionChangeResponse;
import com.taskmentor.taskmentor.dto.SessionTopicsResponse;
import com.taskmentor.taskmentor.dto.UncoveredBookingsResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.FieldException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.BookingRepository.BookedCourse;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import com.taskmentor.taskmentor.service.NoticeEmails.Cause;
import com.taskmentor.taskmentor.util.CampusTime;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Component
public class SlotBookings {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final TaskRepository taskRepository;
    private final SlotBookingQueries queries;
    private final BookingPolicy policy;
    private final BookingNotices notices;
    private final ZoneId campusZone;

    SlotBookings(BookingRepository bookingRepository,
                 SlotRepository slotRepository,
                 StudentProfileRepository studentProfileRepository,
                 MentorProfileRepository mentorProfileRepository,
                 TaskRepository taskRepository,
                 SlotBookingQueries queries,
                 BookingPolicy policy,
                 BookingNotices notices,
                 @Value("${campus.timezone}") ZoneId campusZone) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.taskRepository = taskRepository;
        this.queries = queries;
        this.policy = policy;
        this.notices = notices;
        this.campusZone = campusZone;
    }

    @Transactional
    public Booking book(Long studentUserId, BookingRequest request, Instant now) {
        StudentProfile student = lockStudent(studentUserId);

        if (bookingRepository.existsByStudent_StudentIdAndSlot_SlotIdAndStatus(
                student.getStudentId(), request.slotId(), BookingStatus.BOOKED)) {
            throw new ConflictException("You already booked this session");
        }
        if (bookingRepository.countUpcoming(student.getStudentId(), now) >= policy.maxUpcoming()) {
            throw new ConflictException("You can have at most " + policy.maxUpcoming() + " upcoming bookings");
        }

        Task task = request.taskId() == null ? null : lockTask(request.taskId());
        if (task != null && task.getCourse() != null && student.getCollegeId() == null) {
            throw new ConflictException("Add your college ID to your profile before booking tutoring");
        }
        Slot slot = takeSeat(request.slotId(), now);
        if (slot.getMentor().getUser().getUserId().equals(studentUserId)) {
            throw new BadRequestException("You cannot book your own session");
        }
        slotRepository.findTaughtOverlap(studentUserId, slot.getStartsAt(), slot.getEndsAt()).ifPresent(teaching -> {
            throw new ConflictException("You teach at that time (" + CampusTime.describe(teaching.getStartsAt(), teaching.getEndsAt(), campusZone)
                    + "). Cancel that session first");
        });
        if (bookingRepository.overlapsExisting(student.getStudentId(), slot.getStartsAt(), slot.getEndsAt())) {
            throw new ConflictException("You already have a booking at that time");
        }

        requireOffered(task, slot.getMentor());
        if (!slot.allows(task)) {
            throw new ConflictException("This session doesn't cover that. Choose another time or topic");
        }
        Booking booking = queries.insert(new Booking(student, slot, task, request.studentMsg(), now));
        notices.booked(booking, now);
        return booking;
    }

    @Transactional
    public Booking cancel(Long bookingId, Long studentUserId, String reason, Instant now) {
        Long slotId = bookingRepository.findSlotIdForStudent(bookingId, studentUserId)
                .orElseThrow(SlotBookings::bookingNotFound);
        lockSlots(List.of(slotId));
        Booking booking = bookingRepository.findById(bookingId).orElseThrow(SlotBookings::bookingNotFound);

        if (booking.getStatus() == BookingStatus.BOOKED && !policy.canCancel(booking, now)) {
            throw new ConflictException("It is too late to cancel this booking. Email your mentor instead");
        }
        boolean cancelledNow = queries.markCancelled(bookingId, reason == null || reason.isBlank() ? null : reason, now);
        if (cancelledNow) {
            queries.releaseSeat(slotId);
        }
        queries.refresh(booking);
        Booking cancelled = bookingRepository.findWithDetails(bookingId).orElseThrow(SlotBookings::bookingNotFound);
        if (cancelledNow) {
            notices.cancelledByStudent(cancelled, now);
        }
        return cancelled;
    }

    @Transactional
    public List<Slot> cancelSessions(Long mentorUserId, Collection<Long> slotIds, String reason, Instant now) {
        MentorProfile mentor = lockMentor(mentorUserId);
        mentor.requireApproved();
        List<Slot> slots = lockSlots(slotIds);
        if (slots.stream().anyMatch(slot -> !slot.getMentor().getMentorId().equals(mentor.getMentorId()))) {
            throw sessionNotFound();
        }
        List<Slot> open = slots.stream().filter(slot -> slot.getStatus() == SlotStatus.OPEN).toList();
        open.forEach(slot -> requireMentorCanCancel(slot, now));
        List<Long> bookingIds = bookingRepository.findBookedIds(slotIds(open));
        queries.cancelSessions(slotIds(open), CancelledBy.MENTOR, reason, now);
        open.forEach(queries::refresh);
        notices.cancelled(Cause.MENTOR_CANCELLED, open, bookingIds, reason, now);
        return slots;
    }

    @Transactional(readOnly = true)
    public SessionChangePreview previewCancelOutsideNotice(Collection<Long> slotIds, Instant now) {
        List<Slot> open = openNotStarted(slotRepository.findAllById(slotIds), now);
        List<Slot> cancelling = outsideNotice(open, now);
        List<Slot> kept = open.stream().filter(slot -> !cancelling.contains(slot)).toList();
        return new SessionChangePreview(slotIds(cancelling), slotIds(kept), bookingRepository.findBookedIds(slotIds(cancelling)));
    }

    @Transactional
    public SessionChangeResponse cancelSessionsOutsideNotice(Collection<Long> slotIds, Set<Long> seenBookingIds,
                                                             String reason, Instant now) {
        List<Slot> open = openNotStarted(lockSlots(slotIds), now);
        List<Slot> cancelling = outsideNotice(open, now);
        List<Long> bookingIds = bookingRepository.findBookedIds(slotIds(cancelling));
        if (!seenBookingIds.equals(Set.copyOf(bookingIds))) {
            throw new ConflictException("The bookings for these sessions just changed. Check them and save again");
        }
        if (!bookingIds.isEmpty() && (reason == null || reason.isBlank())) {
            throw new FieldException("cancelReason", "Tell your students why their bookings are cancelled");
        }
        queries.cancelSessions(slotIds(cancelling), CancelledBy.MENTOR, reason, now);
        notices.cancelled(Cause.MENTOR_CANCELLED, cancelling, bookingIds, reason, now);
        return new SessionChangeResponse(cancelling.size(), open.size() - cancelling.size(), bookingIds.size());
    }

    @Transactional
    public List<SessionMove> moveSessionsOutsideNotice(List<SessionMove> moves, Set<Long> seenBookingIds, Instant now) {
        List<Slot> locked = lockSlots(SessionMove.ids(moves));
        Set<Long> open = Set.copyOf(slotIds(openNotStarted(locked, now)));
        List<SessionMove> moving = moves.stream().filter(move -> open.contains(move.slotId())
                && policy.canMove(move.oldStartsAt(), move.newStartsAt(), now)).toList();
        if (moving.isEmpty()) {
            throw new ConflictException(policy.tooLateToMove());
        }
        List<Long> bookingIds = bookingRepository.findBookedIds(SessionMove.ids(moving));
        if (!seenBookingIds.equals(Set.copyOf(bookingIds))) {
            throw new ConflictException("The bookings for these sessions just changed. Check them and save again");
        }
        queries.moveSessions(moving, now);
        Set<Long> moved = Set.copyOf(SessionMove.ids(moving));
        List<Slot> movedSlots = locked.stream().filter(slot -> moved.contains(slot.getSlotId())).toList();
        movedSlots.forEach(queries::refresh);
        notices.moved(movedSlots, bookingIds, moving, now);
        return moving;
    }

    private static List<Slot> openNotStarted(List<Slot> slots, Instant now) {
        return slots.stream()
                .filter(slot -> slot.getStatus() == SlotStatus.OPEN && slot.getStartsAt().isAfter(now))
                .sorted(Comparator.comparing(Slot::getStartsAt))
                .toList();
    }

    private List<Slot> outsideNotice(List<Slot> open, Instant now) {
        List<Slot> cancelling = open.stream().filter(slot -> policy.mentorCanCancel(slot, now)).toList();
        if (cancelling.isEmpty()) {
            throw tooLateToCancel();
        }
        return cancelling;
    }

    @Transactional
    public CancelledSessions cancelAllNotStarted(Long mentorId, Instant now) {
        lockMentorById(mentorId);
        List<Slot> sessions = lockOpenNotStarted(mentorId, now);
        List<Long> slotIds = slotIds(sessions);
        List<Long> bookingIds = bookingRepository.findBookedIds(slotIds);
        queries.cancelSessions(slotIds, CancelledBy.ADMIN, null, now);
        sessions.forEach(queries::refresh);
        notices.cancelled(Cause.MENTOR_REMOVED, sessions, bookingIds, null, now);
        return new CancelledSessions(sessions, bookingRepository.findAllWithDetails(bookingIds));
    }

    @Transactional
    public List<Booking> cancelForTask(Long taskId, CancelledBy cancelledBy, String reason, Instant now) {
        lockTask(taskId);
        Instant after = cancelledBy == CancelledBy.MENTOR ? now.plus(policy.mentorCancelNotice()) : now;
        List<Slot> slots = lockBookedForTask(taskId, after);
        List<Long> slotIds = slotIds(slots);
        List<Long> bookingIds = bookingRepository.findBookedIdsForTask(slotIds, taskId);
        queries.cancelBookings(bookingIds, slotIds, cancelledBy, reason, now);
        notices.cancelled(cancelledBy == CancelledBy.ADMIN ? Cause.COURSE_WITHDRAWN : Cause.COURSE_DROPPED, slots,
                bookingIds, reason, now);
        return bookingRepository.findAllWithDetails(bookingIds);
    }

    @Transactional(readOnly = true)
    public UncoveredBookingsResponse findUncovered(List<Long> slotIds, Collection<Long> courseIds, Instant now) {
        List<BookedCourse> uncovered = uncovered(slotIds, courseIds);
        return new UncoveredBookingsResponse(bookingIds(uncovered), uncovered.size() - cancellable(uncovered, now).size());
    }

    @Transactional
    public SessionTopicsResponse changeTopics(List<Long> slotIds, Collection<MentorCourse> courses,
                                              Set<Long> seenBookingIds, String cancelReason, Instant now) {
        List<Slot> slots = lockSlots(slotIds);
        if (courses == null && slots.stream().anyMatch(Slot::isDropIn)) {
            throw new BadRequestException("Drop-in sessions must list the courses they cover");
        }
        List<BookedCourse> uncovered = uncovered(slotIds,
                courses == null ? null : courses.stream().map(MentorCourse::getCourseId).toList());
        if (!seenBookingIds.equals(Set.copyOf(bookingIds(uncovered)))) {
            throw new ConflictException("The bookings for this session just changed. Check them and save again");
        }
        slots.forEach(slot -> {
            if (courses == null) {
                slot.openToAnyTopic();
            } else {
                slot.limitTo(courses);
            }
        });
        List<Long> cancelled = cancelReason == null ? List.of() : bookingIds(cancellable(uncovered, now));
        if (!cancelled.isEmpty()) {
            queries.cancelBookings(cancelled, slotIds, CancelledBy.MENTOR, cancelReason, now);
            notices.cancelled(Cause.COURSES_CHANGED, slots, cancelled, cancelReason, now);
        }
        return new SessionTopicsResponse(slots.size(), cancelled.size(), uncovered.size() - cancelled.size());
    }

    private List<BookedCourse> uncovered(List<Long> slotIds, Collection<Long> courseIds) {
        return courseIds == null ? List.of() : bookingRepository.findBookedCourses(slotIds).stream()
                .filter(booking -> booking.getCourseId() == null || !courseIds.contains(booking.getCourseId()))
                .toList();
    }

    private List<BookedCourse> cancellable(List<BookedCourse> bookings, Instant now) {
        return bookings.stream().filter(booking -> policy.mentorCanCancel(booking.getStartsAt(), now)).toList();
    }

    private static List<Long> bookingIds(List<BookedCourse> bookings) {
        return bookings.stream().map(BookedCourse::getBookingId).toList();
    }

    private static List<Long> slotIds(List<Slot> slots) {
        return slots.stream().map(Slot::getSlotId).toList();
    }

    private MentorProfile lockMentor(Long userId) {
        return mentorProfileRepository.findByUserIdForUpdate(userId).orElseThrow(SlotBookings::sessionNotFound);
    }

    private void lockMentorById(Long mentorId) {
        mentorProfileRepository.findByIdForUpdate(mentorId).orElseThrow(() -> new NotFoundException("Mentor not found"));
    }

    private StudentProfile lockStudent(Long userId) {
        return studentProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your student profile before booking a session"));
    }

    private List<Slot> lockSlots(Collection<Long> slotIds) {
        List<Slot> slots = slotRepository.findAllByIdForUpdate(slotIds);
        if (slots.size() != slotIds.size()) {
            throw sessionNotFound();
        }
        return slots;
    }

    private List<Slot> lockOpenNotStarted(Long mentorId, Instant now) {
        return slotRepository.findOpenNotStartedForUpdate(mentorId, now);
    }

    private List<Slot> lockBookedForTask(Long taskId, Instant after) {
        return slotRepository.findBookedForTaskForUpdate(taskId, after);
    }

    private void requireMentorCanCancel(Slot slot, Instant now) {
        if (!slot.getStartsAt().isAfter(now)) {
            throw new ConflictException("This session has already started");
        }
        if (!policy.mentorCanCancel(slot, now)) {
            throw tooLateToCancel();
        }
    }

    private ConflictException tooLateToCancel() {
        return new ConflictException("Sessions can be cancelled up to " + policy.mentorNotice()
                + " before they start. Email your students instead");
    }

    private Slot takeSeat(Long slotId, Instant now) {
        boolean seatTaken = queries.takeSeat(slotId, now);
        Slot slot = slotRepository.findById(slotId).orElseThrow(() -> new NotFoundException("Session not found"));
        if (seatTaken) {
            return slot;
        }
        if (slot.getStatus() == SlotStatus.CANCELLED) {
            throw new ConflictException("This session was cancelled");
        }
        if (slot.isDropIn()) {
            throw new ConflictException("Drop-in sessions don't take bookings. Turn up and check in");
        }
        if (slot.getMentor().getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ConflictException("This mentor is no longer available");
        }
        if (!slot.getStartsAt().isAfter(now)) {
            throw new ConflictException("This session has already started");
        }
        throw new ConflictException("This session is full");
    }

    private Task lockTask(Long taskId) {
        return taskRepository.findByIdForShare(taskId).orElseThrow(() -> new NotFoundException("Task not found"));
    }

    private static void requireOffered(Task task, MentorProfile mentor) {
        if (task == null) {
            return;
        }
        if (!task.getMentor().getMentorId().equals(mentor.getMentorId())) {
            throw new BadRequestException("That task is not offered by this mentor");
        }
        if (task.isHidden()) {
            throw new ConflictException("This mentor no longer offers that task");
        }
    }

    private static NotFoundException sessionNotFound() {
        return new NotFoundException("Session not found");
    }

    private static NotFoundException bookingNotFound() {
        return new NotFoundException("Booking not found");
    }
}
