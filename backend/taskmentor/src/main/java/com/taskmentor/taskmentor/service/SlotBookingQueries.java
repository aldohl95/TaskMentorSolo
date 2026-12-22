package com.taskmentor.taskmentor.service;

import com.taskmentor.taskmentor.enums.CancelledBy;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.Slot;
import com.taskmentor.taskmentor.repository.MentorProfileRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;

@Repository
class SlotBookingQueries {

    private final EntityManager entityManager;

    SlotBookingQueries(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    Booking insert(Booking booking) {
        entityManager.persist(booking);
        return booking;
    }

    boolean takeSeat(Long slotId, Instant now) {
        return entityManager.createQuery("UPDATE Slot s SET s.bookedCount = s.bookedCount + 1 "
                        + "WHERE s.slotId = :slotId AND s.startsAt > :now "
                        + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.dropIn = false "
                        + "AND s.bookedCount < s.capacity "
                        + "AND EXISTS (SELECT m FROM MentorProfile m WHERE m.mentorId = s.mentor.mentorId AND "
                        + MentorProfileRepository.APPROVED + ")")
                .setParameter("slotId", slotId)
                .setParameter("now", now)
                .executeUpdate() == 1;
    }

    void releaseSeat(Long slotId) {
        entityManager.createQuery("UPDATE Slot s SET s.bookedCount = s.bookedCount - 1 WHERE s.slotId = :slotId")
                .setParameter("slotId", slotId)
                .executeUpdate();
    }

    boolean markCancelled(Long bookingId, String reason, Instant now) {
        return entityManager.createQuery("UPDATE Booking b "
                        + "SET b.status = com.taskmentor.taskmentor.enums.BookingStatus.CANCELLED, b.cancelledAt = :now, "
                        + "b.cancelledBy = com.taskmentor.taskmentor.enums.CancelledBy.STUDENT, b.cancelReason = :reason "
                        + "WHERE b.bookingId = :bookingId "
                        + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
                .setParameter("bookingId", bookingId)
                .setParameter("reason", reason)
                .setParameter("now", now)
                .executeUpdate() == 1;
    }

    void cancelBookings(Collection<Long> bookingIds, Collection<Long> slotIds, CancelledBy cancelledBy, String reason,
                        Instant now) {
        entityManager.createQuery("UPDATE Booking b "
                        + "SET b.status = com.taskmentor.taskmentor.enums.BookingStatus.CANCELLED, b.cancelledAt = :now, "
                        + "b.cancelledBy = :cancelledBy, b.cancelReason = :reason WHERE b.bookingId IN :bookingIds")
                .setParameter("bookingIds", bookingIds)
                .setParameter("now", now)
                .setParameter("cancelledBy", cancelledBy)
                .setParameter("reason", reason)
                .executeUpdate();
        entityManager.createQuery("UPDATE Slot s SET s.bookedCount = (SELECT CAST(COUNT(b) AS Integer) FROM Booking b "
                        + "WHERE b.slot.slotId = s.slotId "
                        + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED) "
                        + "WHERE s.slotId IN :slotIds")
                .setParameter("slotIds", slotIds)
                .executeUpdate();
    }

    void refresh(Slot slot) {
        entityManager.refresh(slot);
    }

    void cancelSessions(Collection<Long> slotIds, CancelledBy cancelledBy, String reason, Instant now) {
        entityManager.createQuery("UPDATE Booking b "
                        + "SET b.status = com.taskmentor.taskmentor.enums.BookingStatus.CANCELLED, b.cancelledAt = :now, "
                        + "b.cancelledBy = :cancelledBy, b.cancelReason = :reason "
                        + "WHERE b.slot.slotId IN :slotIds "
                        + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
                .setParameter("slotIds", slotIds)
                .setParameter("now", now)
                .setParameter("cancelledBy", cancelledBy)
                .setParameter("reason", reason)
                .executeUpdate();
        entityManager.createQuery("UPDATE Slot s "
                        + "SET s.status = com.taskmentor.taskmentor.enums.SlotStatus.CANCELLED, s.bookedCount = 0 "
                        + "WHERE s.slotId IN :slotIds")
                .setParameter("slotIds", slotIds)
                .executeUpdate();
    }
}
