package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.dto.BookingResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.OpenSlotResponse;
import com.taskmentor.taskmentor.dto.StudentProfileResponse;
import com.taskmentor.taskmentor.dto.TaskResponse;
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
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.repository.StudentProfileRepository;
import com.taskmentor.taskmentor.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/** Anything that locks rows here must lock in the order student, slot, booking, or two requests can deadlock. */
@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final TaskRepository taskRepository;
    private final BookingPolicy policy;
    private final ZoneId campusZone;

    public BookingService(BookingRepository bookingRepository,
                          SlotRepository slotRepository,
                          StudentProfileRepository studentProfileRepository,
                          MentorProfileRepository mentorProfileRepository,
                          TaskRepository taskRepository,
                          BookingPolicy policy,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.taskRepository = taskRepository;
        this.policy = policy;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<OpenSlotResponse> getBookableSlots(Long mentorId, Long userId) {
        if (!mentorProfileRepository.existsById(mentorId)) {
            throw new NotFoundException("Mentor not found");
        }
        return slotRepository.findBookable(mentorId, userId, Instant.now()).stream().map(this::toOpenSlot).toList();
    }

    @Transactional
    public BookingResponse book(Long userId, BookingRequest request) {
        StudentProfile student = studentProfileRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ConflictException("Complete your student profile before booking a session"));
        Instant now = Instant.now();

        if (bookingRepository.existsByStudent_StudentIdAndSlot_SlotIdAndStatus(
                student.getStudentId(), request.slotId(), BookingStatus.BOOKED)) {
            throw new ConflictException("You already booked this session");
        }
        if (bookingRepository.countUpcoming(student.getStudentId(), now) >= policy.maxUpcoming()) {
            throw new ConflictException("You can have at most " + policy.maxUpcoming() + " upcoming bookings");
        }

        Slot slot = takeSeat(request.slotId(), now);
        if (slot.getMentor().getUser().getUserId().equals(userId)) {
            throw new BadRequestException("You cannot book your own session");
        }
        if (bookingRepository.overlapsExisting(student.getStudentId(), slot.getStartsAt(), slot.getEndsAt())) {
            throw new ConflictException("You already have a booking at that time");
        }

        Task task = findTask(request.taskId(), slot.getMentor());
        return toResponse(bookingRepository.save(new Booking(student, slot, task, request.studentMsg(), now)));
    }

    @Transactional
    public BookingResponse cancel(Long bookingId, Long userId) {
        Long slotId = bookingRepository.findSlotIdForStudent(bookingId, userId)
                .orElseThrow(BookingService::bookingNotFound);
        Slot slot = slotRepository.findByIdForUpdate(slotId).orElseThrow(BookingService::bookingNotFound);
        Instant now = Instant.now();

        if (!policy.canCancel(slot, now)
                && bookingRepository.existsByBookingIdAndStatus(bookingId, BookingStatus.BOOKED)) {
            throw new ConflictException("It is too late to cancel this booking. Email your mentor instead");
        }
        if (bookingRepository.markCancelled(bookingId, now) == 1) {
            slotRepository.releaseSeat(slotId);
        }
        return toResponse(bookingRepository.findWithDetails(bookingId).orElseThrow(BookingService::bookingNotFound));
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long bookingId, Long userId) {
        return bookingRepository.findWithDetails(bookingId)
                .filter(booking -> booking.getStudent().getUser().getUserId().equals(userId)
                        || booking.getSlot().getMentor().getUser().getUserId().equals(userId))
                .map(this::toResponse)
                .orElseThrow(BookingService::bookingNotFound);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForStudent(Long userId) {
        return bookingRepository.findForStudent(userId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForMentor(Long userId) {
        return bookingRepository.findForMentor(userId).stream().map(this::toResponse).toList();
    }

    private Slot takeSeat(Long slotId, Instant now) {
        boolean seatTaken = slotRepository.takeSeat(slotId, now) == 1;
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

    private OffsetDateTime campusTime(Instant instant) {
        return instant == null ? null : instant.atZone(campusZone).toOffsetDateTime();
    }

    private OpenSlotResponse toOpenSlot(Slot slot) {
        return new OpenSlotResponse(
                slot.getSlotId(),
                campusTime(slot.getStartsAt()),
                campusTime(slot.getEndsAt()),
                slot.getCapacity() - slot.getBookedCount(),
                slot.getMode(),
                slot.getBuilding(),
                slot.getRoom(),
                campusTime(policy.cancelUntil(slot)));
    }

    private BookingResponse toResponse(Booking booking) {
        Slot slot = booking.getSlot();
        MentorProfile mentor = slot.getMentor();
        boolean showContact = booking.getStatus() == BookingStatus.BOOKED && Instant.now().isBefore(slot.getEndsAt());
        return new BookingResponse(
                booking.getBookingId(),
                toResponse(booking.getStudent()),
                toResponse(mentor),
                booking.getTask() == null ? null : toResponse(booking.getTask()),
                campusTime(slot.getStartsAt()),
                campusTime(slot.getEndsAt()),
                slot.getMode(),
                slot.getBuilding(),
                slot.getRoom(),
                showContact ? slot.getMeetingLink() : null,
                showContact ? mentor.getUser().getEmail() : null,
                booking.getStatus(),
                booking.getStudentMsg(),
                campusTime(policy.cancelUntil(slot)),
                campusTime(booking.getCreatedAt()),
                campusTime(booking.getCancelledAt()));
    }

    private static StudentProfileResponse toResponse(StudentProfile student) {
        return new StudentProfileResponse(
                student.getStudentId(),
                student.getUser().getUserId(),
                student.getFirstName(),
                student.getLastName(),
                student.getBio(),
                student.getMajor(),
                student.getGradYear(),
                student.getInterests());
    }

    private static MentorProfileResponse toResponse(MentorProfile mentor) {
        return new MentorProfileResponse(
                mentor.getMentorId(),
                mentor.getUser().getUserId(),
                mentor.getFirstName(),
                mentor.getLastName(),
                mentor.getBio(),
                mentor.getRoleTitle(),
                mentor.getCompany(),
                mentor.getYrsExp(),
                mentor.getIndustries(),
                mentor.getExpertise(),
                mentor.getPhotoUrl(),
                null);
    }

    private static TaskResponse toResponse(Task task) {
        return new TaskResponse(
                task.getTaskId(),
                task.getTitle(),
                task.getDescription(),
                task.getDuration(),
                task.getCategory(),
                task.getMentor().getMentorId());
    }
}
