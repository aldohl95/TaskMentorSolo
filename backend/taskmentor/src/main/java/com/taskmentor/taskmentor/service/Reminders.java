package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.email.Email;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorProfile;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.BookingRepository;
import com.taskmentor.taskmentor.repository.SlotRepository;
import com.taskmentor.taskmentor.service.BookingEmails.Attendee;
import com.taskmentor.taskmentor.service.BookingEmails.DaySession;
import com.taskmentor.taskmentor.service.BookingEmails.Details;
import com.taskmentor.taskmentor.service.BookingEmails.Person;
import com.taskmentor.taskmentor.service.EmailOutbox.Delivery;
import com.taskmentor.taskmentor.util.ConstraintNames;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.mapping;
import static java.util.stream.Collectors.toList;

@Component
class Reminders {

    private static final Logger log = LoggerFactory.getLogger(Reminders.class);

    private static final Duration MENTORS_AHEAD = Duration.ofHours(24);

    private enum StudentReminder {
        DAY_BEFORE(Duration.ofHours(24), Duration.ofHours(1)),
        HOUR_BEFORE(Duration.ofHours(1), Duration.ZERO);

        private final Duration ahead;
        private final Duration uselessFrom;

        StudentReminder(Duration ahead, Duration uselessFrom) {
            this.ahead = ahead;
            this.uselessFrom = uselessFrom;
        }
    }

    private static final String DUE_FOR_STUDENTS = "SELECT b.booking_id, b.slot_id, k.once_key FROM bookings b "
            + "JOIN slots s ON s.slot_id = b.slot_id CROSS JOIN LATERAL (SELECT 'booking/' || b.booking_id || '/' "
            + "|| CAST(:hours AS text) || 'h' || COALESCE('/moved ' || EXTRACT(EPOCH FROM s.moved_at), '') AS once_key) k "
            + "WHERE b.status = 'BOOKED' AND s.status = 'OPEN' AND s.starts_at > :earliest AND s.starts_at <= :latest "
            + "AND GREATEST(b.created_at, s.moved_at) <= s.starts_at - CAST(:hours || ' hours' AS interval) "
            + "AND (CAST(:bookingId AS bigint) IS NULL OR b.booking_id = :bookingId) "
            + "AND NOT EXISTS (SELECT 1 FROM email_outbox e WHERE e.once_key = k.once_key)";

    private static final String MENTOR_SESSIONS = "FROM slots s JOIN availability_rules r ON r.rule_id = s.rule_id "
            + "CROSS JOIN LATERAL (SELECT MIN(b.created_at) AS first_booked_at FROM bookings b "
            + "WHERE b.slot_id = s.slot_id AND b.status = 'BOOKED') f "
            + "CROSS JOIN LATERAL (SELECT CAST(s.starts_at AT TIME ZONE CAST(:zone AS text) AS date) AS day) d "
            + "CROSS JOIN LATERAL (SELECT 'mentor/' || s.mentor_id || '/' || d.day AS once_key) k "
            + "WHERE s.status = 'OPEN' AND s.starts_at > :now AND (s.drop_in OR f.first_booked_at IS NOT NULL) ";

    private static final String DUE_FOR_MENTORS = "SELECT DISTINCT s.mentor_id, CAST(d.day AS text), k.once_key "
            + MENTOR_SESSIONS
            + "AND s.starts_at <= :latest AND GREATEST(CASE WHEN s.drop_in THEN r.created_at ELSE f.first_booked_at END, "
            + "s.moved_at) <= s.starts_at - CAST(:hours || ' hours' AS interval) "
            + "AND NOT EXISTS (SELECT 1 FROM email_outbox e WHERE e.once_key = k.once_key "
            + "AND NOT (e.status IN ('FAILED', 'EXPIRED') AND e.send_until <= :now))";

    private static final String SESSIONS_THAT_DAY = "SELECT s.slot_id " + MENTOR_SESSIONS
            + "AND s.mentor_id = :mentorId AND d.day = CAST(:day AS date)";

    private record DueBooking(long bookingId, long slotId, String onceKey) {
    }

    private record DueDay(long mentorId, String day, String onceKey) {
    }

    private final EntityManager entityManager;
    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;
    private final BookingPolicy policy;
    private final BookingEmails emails;
    private final EmailOutbox outbox;
    private final TransactionTemplate eachReminder;
    private final String campusZone;

    Reminders(EntityManager entityManager, BookingRepository bookingRepository, SlotRepository slotRepository,
              BookingPolicy policy, BookingEmails emails, EmailOutbox outbox, PlatformTransactionManager transactions,
              @Value("${campus.timezone}") ZoneId campusZone) {
        this.entityManager = entityManager;
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.policy = policy;
        this.emails = emails;
        this.outbox = outbox;
        this.eachReminder = new TransactionTemplate(transactions);
        this.campusZone = campusZone.getId();
    }

    void queueDue(Instant now) {
        queueForStudents(StudentReminder.DAY_BEFORE, now);
        queueForStudents(StudentReminder.HOUR_BEFORE, now);
        queueForMentors(now);
    }

    private void queueForStudents(StudentReminder reminder, Instant now) {
        due(reminder, null, now).forEach(due -> queueSafely(BookingNotices.aboutBooking(due.bookingId()), () -> {
            slotRepository.findAllByIdForUpdate(List.of(due.slotId()));
            due(reminder, due.bookingId(), now).forEach(stillDue -> remind(stillDue, reminder, now));
        }));
    }

    private void remind(DueBooking due, StudentReminder reminder, Instant now) {
        Booking booking = bookingRepository.findWithDetails(due.bookingId()).orElseThrow();
        Details details = Details.of(booking, policy.contactDetails(booking, now));
        Email email = switch (reminder) {
            case DAY_BEFORE -> emails.dayBefore(details, policy.cancelUntil(booking), now);
            case HOUR_BEFORE -> emails.hourBefore(details);
        };
        outbox.add(email, new Delivery(BookingNotices.aboutBooking(due.bookingId()), due.onceKey(),
                booking.getSlot().getStartsAt().minus(reminder.uselessFrom)), now);
    }

    private List<DueBooking> due(StudentReminder reminder, Long bookingId, Instant now) {
        List<?> rows = entityManager.createNativeQuery(DUE_FOR_STUDENTS)
                .setParameter("hours", String.valueOf(reminder.ahead.toHours()))
                .setParameter("bookingId", bookingId)
                .setParameter("earliest", now.plus(reminder.uselessFrom))
                .setParameter("latest", now.plus(reminder.ahead))
                .getResultList();
        return rows.stream().map(Object[].class::cast)
                .map(row -> new DueBooking(((Number) row[0]).longValue(), ((Number) row[1]).longValue(), (String) row[2]))
                .toList();
    }

    private void queueForMentors(Instant now) {
        dueDays(now).forEach(due -> queueSafely(BookingNotices.aboutMentor(due.mentorId()), () -> {
            List<Slot> locked = slotRepository.findAllByIdForUpdate(sessionsThatDay(due, now));
            if (dueDays(now).contains(due)) {
                Set<Long> stillOn = Set.copyOf(sessionsThatDay(due, now));
                remind(due, locked.stream().filter(session -> stillOn.contains(session.getSlotId()))
                        .sorted(Comparator.comparing(Slot::getStartsAt)).toList(), now);
            }
        }));
    }

    private void remind(DueDay due, List<Slot> sessions, Instant now) {
        List<Long> slotIds = sessions.stream().map(Slot::getSlotId).toList();
        Map<Long, List<Attendee>> attendees = bookingRepository.findActiveForSlots(slotIds).stream()
                .collect(groupingBy(booking -> booking.getSlot().getSlotId(), mapping(Attendee::of, toList())));
        MentorProfile mentor = sessions.get(0).getMentor();
        outbox.add(emails.mentorDay(new Person(mentor.getUser().getEmail(), mentor.getFirstName(), mentor.getLastName()),
                        sessions.stream().map(session -> new DaySession(SessionLine.of(session), session.isDropIn(),
                                attendees.getOrDefault(session.getSlotId(), List.of()))).toList()),
                new Delivery(BookingNotices.aboutMentor(due.mentorId()), due.onceKey(), sessions.get(0).getStartsAt()), now);
    }

    private List<DueDay> dueDays(Instant now) {
        List<?> rows = entityManager.createNativeQuery(DUE_FOR_MENTORS)
                .setParameter("zone", campusZone)
                .setParameter("now", now)
                .setParameter("latest", now.plus(MENTORS_AHEAD))
                .setParameter("hours", String.valueOf(MENTORS_AHEAD.toHours()))
                .getResultList();
        return rows.stream().map(Object[].class::cast)
                .map(row -> new DueDay(((Number) row[0]).longValue(), (String) row[1], (String) row[2]))
                .toList();
    }

    private List<Long> sessionsThatDay(DueDay due, Instant now) {
        List<?> ids = entityManager.createNativeQuery(SESSIONS_THAT_DAY)
                .setParameter("zone", campusZone)
                .setParameter("now", now)
                .setParameter("mentorId", due.mentorId())
                .setParameter("day", due.day())
                .getResultList();
        return ids.stream().map(id -> ((Number) id).longValue()).toList();
    }

    private void queueSafely(String about, Runnable reminder) {
        try {
            eachReminder.executeWithoutResult(status -> reminder.run());
        } catch (RuntimeException failure) {
            log.error("A reminder could not be written ({}): {}, constraint {}", about, failure.getClass().getSimpleName(),
                    ConstraintNames.of(failure));
        }
    }
}
