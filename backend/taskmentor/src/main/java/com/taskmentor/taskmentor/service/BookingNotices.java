package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.ApprovalStatus;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.model.Task;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.service.NoticeEmails.Cause;
import com.taskmentor.taskmentor.service.NoticeEmails.Notice;
import com.taskmentor.taskmentor.service.NoticeEmails.Session;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;

@Component
class BookingNotices {

    private final BookingRepository bookingRepository;
    private final NoticeEmails emails;
    private final EmailOutbox outbox;
    private final BookingPolicy policy;

    BookingNotices(BookingRepository bookingRepository, NoticeEmails emails, EmailOutbox outbox, BookingPolicy policy) {
        this.bookingRepository = bookingRepository;
        this.emails = emails;
        this.outbox = outbox;
        this.policy = policy;
    }

    void cancelled(Cause cause, Collection<Long> bookingIds, String reason, Instant now) {
        byStudent(bookingIds).forEach(bookings -> outbox.add(emails.write(notice(cause, bookings, reason,
                booking -> session(booking.getSlot(), null, ContactDetails.HIDDEN))), now));
    }

    void moved(Collection<Long> bookingIds, List<SessionMove> moves, Instant now) {
        Map<Long, SessionMove> bySlot = moves.stream().collect(toMap(SessionMove::slotId, move -> move));
        byStudent(bookingIds).forEach(bookings -> outbox.add(emails.write(notice(Cause.MOVED, bookings, null,
                booking -> session(booking.getSlot(), bySlot.get(booking.getSlot().getSlotId()),
                        policy.contactDetails(booking, now)))), now));
    }

    private Collection<List<Booking>> byStudent(Collection<Long> bookingIds) {
        if (bookingIds.isEmpty()) {
            return List.of();
        }
        return bookingRepository.findAllWithDetails(bookingIds).stream()
                .sorted(Comparator.comparing((Booking booking) -> booking.getSlot().getStartsAt()))
                .collect(groupingBy(booking -> booking.getStudent().getStudentId(), LinkedHashMap::new, toList()))
                .values();
    }

    private static Notice notice(Cause cause, List<Booking> bookings, String reason, Function<Booking, Session> session) {
        Booking first = bookings.get(0);
        MentorProfile mentor = first.getSlot().getMentor();
        return new Notice(cause, first.getStudent().getUser().getEmail(), first.getStudent().getFirstName(),
                mentor.getFirstName(), mentor.getLastName(), courseOf(first), reason,
                mentor.getApprovalStatus() == ApprovalStatus.APPROVED, bookings.stream().map(session).toList());
    }

    private static String courseOf(Booking booking) {
        Task task = booking.getTask();
        return task == null || task.getCourse() == null ? null : task.getCourse().getName();
    }

    private static Session session(Slot slot, SessionMove move, ContactDetails contact) {
        Instant wasStartsAt = move == null ? null : move.oldStartsAt();
        Instant wasEndsAt = move == null ? null : move.oldEndsAt();
        return new Session(slot.getStartsAt(), slot.getEndsAt(), slot.getMode(), slot.getBuilding(), slot.getRoom(),
                wasStartsAt, wasEndsAt, contact);
    }
}
