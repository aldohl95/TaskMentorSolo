package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.dto.BookingRequest;
import com.taskmentor.taskmentor.dto.BookingResponse;
import com.taskmentor.taskmentor.dto.MentorProfileResponse;
import com.taskmentor.taskmentor.dto.OpenSlotResponse;
import com.taskmentor.taskmentor.dto.StudentProfileResponse;
import com.taskmentor.taskmentor.dto.TaskCourseResponse;
import com.taskmentor.taskmentor.dto.TaskResponse;
import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.exception.NotFoundException;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.StudentProfile;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final MentorProfileRepository mentorProfileRepository;
    private final SlotBookings slotBookings;
    private final BookingPolicy policy;
    private final ZoneId campusZone;

    public BookingService(BookingRepository bookingRepository,
                          SlotRepository slotRepository,
                          MentorProfileRepository mentorProfileRepository,
                          SlotBookings slotBookings,
                          BookingPolicy policy,
                          @Value("${campus.timezone}") ZoneId campusZone) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.mentorProfileRepository = mentorProfileRepository;
        this.slotBookings = slotBookings;
        this.policy = policy;
        this.campusZone = campusZone;
    }

    @Transactional(readOnly = true)
    public List<OpenSlotResponse> getBookableSlots(Long mentorId, Long userId) {
        if (!mentorProfileRepository.existsByMentorIdAndApprovalStatus(mentorId, ApprovalStatus.APPROVED)) {
            throw new NotFoundException("Mentor not found");
        }
        return slotRepository.findBookable(mentorId, userId, Instant.now()).stream()
                .filter(slot -> !slot.isPaused() && !slot.isDropIn()).map(this::toOpenSlot).toList();
    }

    @Transactional
    public BookingResponse book(Long userId, BookingRequest request) {
        return toResponse(slotBookings.book(userId, request, Instant.now()));
    }

    @Transactional
    public BookingResponse cancel(Long bookingId, Long userId, String reason) {
        return toResponse(slotBookings.cancel(bookingId, userId, reason, Instant.now()));
    }

    @Transactional(readOnly = true)
    public BookingResponse getBooking(Long bookingId, Long userId) {
        Booking booking = bookingRepository.findWithDetails(bookingId).orElseThrow(BookingService::bookingNotFound);
        if (booking.getStudent().getUser().getUserId().equals(userId)) {
            return toResponse(booking);
        }
        if (booking.getSlot().getMentor().getUser().getUserId().equals(userId)) {
            return toMentorView(booking);
        }
        throw bookingNotFound();
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForStudent(Long userId) {
        List<Booking> bookings = bookingRepository.findForStudent(userId);
        Instant now = Instant.now();
        return bookings.stream().map(booking -> toResponse(booking, View.STUDENT, overlaps(booking, bookings, now)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getBookingsForMentor(Long userId) {
        return bookingRepository.findForMentor(userId).stream().map(this::toMentorView).toList();
    }

    private static List<Long> overlaps(Booking booking, List<Booking> bookings, Instant now) {
        if (!activeAndUpcoming(booking, now)) {
            return List.of();
        }
        Slot slot = booking.getSlot();
        return bookings.stream()
                .filter(other -> other != booking && activeAndUpcoming(other, now)
                        && other.getSlot().overlaps(slot.getStartsAt(), slot.getEndsAt()))
                .map(Booking::getBookingId).toList();
    }

    private static boolean activeAndUpcoming(Booking booking, Instant now) {
        return booking.getStatus() == BookingStatus.BOOKED && now.isBefore(booking.getSlot().getStartsAt());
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
                campusTime(policy.cancelUntil(slot)),
                slot.isCoursesOnly(),
                TaskCourseResponse.listedOn(slot));
    }

    private enum View { STUDENT, MENTOR }

    private BookingResponse toMentorView(Booking booking) {
        return toResponse(booking, View.MENTOR, List.of());
    }

    private BookingResponse toResponse(Booking booking) {
        return toResponse(booking, View.STUDENT, List.of());
    }

    private BookingResponse toResponse(Booking booking, View view, List<Long> overlapsBookingIds) {
        boolean studentNameOnly = view == View.MENTOR && booking.getStatus() == BookingStatus.CANCELLED;
        Slot slot = booking.getSlot();
        MentorProfile mentor = slot.getMentor();
        Instant now = Instant.now();
        boolean showContact = booking.getStatus() == BookingStatus.BOOKED && now.isBefore(slot.getEndsAt());
        boolean canBookAgain = booking.getCancelledBy() == CancelledBy.MENTOR && now.isBefore(slot.getStartsAt())
                && mentor.getApprovalStatus() == ApprovalStatus.APPROVED;
        boolean showMoved = view == View.STUDENT && booking.getStatus() == BookingStatus.BOOKED
                && policy.bookedBeforeTheMove(booking) && now.isBefore(slot.getStartsAt());
        return new BookingResponse(
                booking.getBookingId(),
                studentNameOnly ? nameOnly(booking.getStudent()) : toResponse(booking.getStudent()),
                toResponse(mentor),
                booking.getTask() == null ? null : TaskResponse.from(booking.getTask()),
                campusTime(slot.getStartsAt()),
                campusTime(slot.getEndsAt()),
                slot.getMode(),
                slot.getBuilding(),
                slot.getRoom(),
                showContact ? slot.getMeetingLink() : null,
                showContact ? mentor.getUser().getEmail() : null,
                showContact ? booking.getStudent().getUser().getEmail() : null,
                booking.getStatus(),
                booking.getStudentMsg(),
                campusTime(policy.cancelUntil(booking)),
                campusTime(booking.getCreatedAt()),
                campusTime(booking.getCancelledAt()),
                booking.getCancelledBy(),
                booking.getCancelReason(),
                canBookAgain,
                showMoved ? campusTime(slot.getMovedAt()) : null,
                overlapsBookingIds);
    }

    private static StudentProfileResponse nameOnly(StudentProfile student) {
        return new StudentProfileResponse(null, null, student.getFirstName(), student.getLastName(),
                null, null, null, null);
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
        return MentorProfileResponse.from(mentor, null);
    }
}
