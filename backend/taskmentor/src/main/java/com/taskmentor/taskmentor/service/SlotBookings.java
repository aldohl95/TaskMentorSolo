package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.exception.BadRequestException;
import com.taskmentor.taskmentor.exception.ConflictException;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

@Component
public class SlotBookings {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final TaskRepository taskRepository;
    private final SlotBookingQueries queries;
    private final BookingPolicy policy;

    SlotBookings(BookingRepository bookingRepository,
                 SlotRepository slotRepository,
                 StudentProfileRepository studentProfileRepository,
                 MentorProfileRepository mentorProfileRepository,
                 TaskRepository taskRepository,
                 SlotBookingQueries queries,
                 BookingPolicy policy) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.taskRepository = taskRepository;
        this.queries = queries;
        this.policy = policy;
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
        Slot slot = takeSeat(request.slotId(), now);
        if (slot.getMentor().getUser().getUserId().equals(studentUserId)) {
            throw new BadRequestException("You cannot book your own session");
        }
        if (bookingRepository.overlapsExisting(student.getStudentId(), slot.getStartsAt(), slot.getEndsAt())) {
            throw new ConflictException("You already have a booking at that time");
        }

        requireOffered(task, slot.getMentor());
        return queries.insert(new Booking(student, slot, task, request.studentMsg(), now));
    }

    @Transactional
    public Booking cancel(Long bookingId, Long studentUserId, String reason, Instant now) {
        Long slotId = bookingRepository.findSlotIdForStudent(bookingId, studentUserId)
                .orElseThrow(SlotBookings::bookingNotFound);
        Slot slot = lockSlots(List.of(slotId)).get(0);

        if (!policy.canCancel(slot, now)
                && bookingRepository.existsByBookingIdAndStatus(bookingId, BookingStatus.BOOKED)) {
            throw new ConflictException("It is too late to cancel this booking. Email your mentor instead");
        }
        if (queries.markCancelled(bookingId, reason == null || reason.isBlank() ? null : reason, now)) {
            queries.releaseSeat(slotId);
        }
        return bookingRepository.findWithDetails(bookingId).orElseThrow(SlotBookings::bookingNotFound);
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
        queries.cancelSessions(slotIds(open), CancelledBy.MENTOR, reason, now);
        open.forEach(queries::refresh);
        return slots;
    }

    @Transactional
    public List<Booking> cancelAllNotStarted(Long mentorId, Instant now) {
        lockMentorById(mentorId);
        List<Long> slotIds = slotIds(lockOpenNotStarted(mentorId, now));
        List<Long> bookingIds = bookingRepository.findBookedIds(slotIds);
        queries.cancelSessions(slotIds, CancelledBy.ADMIN, null, now);
        return bookingRepository.findAllWithDetails(bookingIds);
    }

    @Transactional
    public List<Booking> cancelForTask(Long taskId, CancelledBy cancelledBy, String reason, Instant now) {
        lockTask(taskId);
        Instant after = cancelledBy == CancelledBy.MENTOR ? now.plus(policy.mentorCancelNotice()) : now;
        List<Long> slotIds = slotIds(lockBookedForTask(taskId, after));
        List<Long> bookingIds = bookingRepository.findBookedIdsForTask(slotIds, taskId);
        queries.cancelBookings(bookingIds, slotIds, cancelledBy, reason, now);
        return bookingRepository.findAllWithDetails(bookingIds);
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
        return slotIds.stream().sorted()
                .map(slotId -> slotRepository.findByIdForUpdate(slotId).orElseThrow(SlotBookings::sessionNotFound))
                .toList();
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
            throw new ConflictException("Sessions can be cancelled up to " + describe(policy.mentorCancelNotice())
                    + " before they start. Email your students instead");
        }
    }

    private static String describe(Duration duration) {
        long minutes = duration.toMinutes();
        if (minutes % 60 != 0) {
            return minutes + (minutes == 1 ? " minute" : " minutes");
        }
        long hours = minutes / 60;
        return hours + (hours == 1 ? " hour" : " hours");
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
