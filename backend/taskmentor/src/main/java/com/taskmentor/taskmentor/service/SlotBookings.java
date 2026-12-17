package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.enums.BookingStatus;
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
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * The only way to change seat counts or booking status, so a slot's booked count always matches its active bookings.
 * Rows are locked in the order mentor, student, slot, booking (many slots lowest ID first), or two requests can deadlock.
 */
@Component
public class SlotBookings {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final TaskRepository taskRepository;
    private final SeatQueries seatQueries;
    private final BookingPolicy policy;

    SlotBookings(BookingRepository bookingRepository,
                 SlotRepository slotRepository,
                 StudentProfileRepository studentProfileRepository,
                 TaskRepository taskRepository,
                 SeatQueries seatQueries,
                 BookingPolicy policy) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.taskRepository = taskRepository;
        this.seatQueries = seatQueries;
        this.policy = policy;
    }

    @Transactional
    public Booking book(Long studentUserId, BookingRequest request, Instant now) {
        StudentProfile student = studentProfileRepository.findByUserIdForUpdate(studentUserId)
                .orElseThrow(() -> new ConflictException("Complete your student profile before booking a session"));

        if (bookingRepository.existsByStudent_StudentIdAndSlot_SlotIdAndStatus(
                student.getStudentId(), request.slotId(), BookingStatus.BOOKED)) {
            throw new ConflictException("You already booked this session");
        }
        if (bookingRepository.countUpcoming(student.getStudentId(), now) >= policy.maxUpcoming()) {
            throw new ConflictException("You can have at most " + policy.maxUpcoming() + " upcoming bookings");
        }

        Slot slot = takeSeat(request.slotId(), now);
        if (slot.getMentor().getUser().getUserId().equals(studentUserId)) {
            throw new BadRequestException("You cannot book your own session");
        }
        if (bookingRepository.overlapsExisting(student.getStudentId(), slot.getStartsAt(), slot.getEndsAt())) {
            throw new ConflictException("You already have a booking at that time");
        }

        Task task = findTask(request.taskId(), slot.getMentor());
        return bookingRepository.save(new Booking(student, slot, task, request.studentMsg(), now));
    }

    @Transactional
    public Booking cancel(Long bookingId, Long studentUserId, Instant now) {
        Long slotId = bookingRepository.findSlotIdForStudent(bookingId, studentUserId)
                .orElseThrow(SlotBookings::bookingNotFound);
        Slot slot = slotRepository.findByIdForUpdate(slotId).orElseThrow(SlotBookings::bookingNotFound);

        if (!policy.canCancel(slot, now)
                && bookingRepository.existsByBookingIdAndStatus(bookingId, BookingStatus.BOOKED)) {
            throw new ConflictException("It is too late to cancel this booking. Email your mentor instead");
        }
        if (seatQueries.markCancelled(bookingId, now)) {
            seatQueries.releaseSeat(slotId);
        }
        return bookingRepository.findWithDetails(bookingId).orElseThrow(SlotBookings::bookingNotFound);
    }

    private Slot takeSeat(Long slotId, Instant now) {
        boolean seatTaken = seatQueries.takeSeat(slotId, now);
        Slot slot = slotRepository.findById(slotId).orElseThrow(() -> new NotFoundException("Session not found"));
        if (seatTaken) {
            return slot;
        }
        if (slot.getStatus() == SlotStatus.CANCELLED) {
            throw new ConflictException("This session was cancelled");
        }
        if (!slot.getStartsAt().isAfter(now)) {
            throw new ConflictException("This session has already started");
        }
        throw new ConflictException("This session is full");
    }

    private Task findTask(Long taskId, MentorProfile mentor) {
        if (taskId == null) {
            return null;
        }
        Task task = taskRepository.findById(taskId).orElseThrow(() -> new NotFoundException("Task not found"));
        if (!task.getMentor().getMentorId().equals(mentor.getMentorId())) {
            throw new BadRequestException("That task is not offered by this mentor");
        }
        return task;
    }

    private static NotFoundException bookingNotFound() {
        return new NotFoundException("Booking not found");
    }
}
