package com.taskmentor.taskmentor.service;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
class SlotBookingQueries {

    private final EntityManager entityManager;

    SlotBookingQueries(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    boolean takeSeat(Long slotId, Instant now) {
        return entityManager.createQuery("UPDATE Slot s SET s.bookedCount = s.bookedCount + 1 "
                        + "WHERE s.slotId = :slotId AND s.startsAt > :now "
                        + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN "
                        + "AND s.bookedCount < s.capacity")
                .setParameter("slotId", slotId)
                .setParameter("now", now)
                .executeUpdate() == 1;
    }

    void releaseSeat(Long slotId) {
        entityManager.createQuery("UPDATE Slot s SET s.bookedCount = s.bookedCount - 1 WHERE s.slotId = :slotId")
                .setParameter("slotId", slotId)
                .executeUpdate();
    }

    boolean markCancelled(Long bookingId, Instant now) {
        return entityManager.createQuery("UPDATE Booking b "
                        + "SET b.status = com.taskmentor.taskmentor.enums.BookingStatus.CANCELLED, b.cancelledAt = :now "
                        + "WHERE b.bookingId = :bookingId "
                        + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
                .setParameter("bookingId", bookingId)
                .setParameter("now", now)
                .executeUpdate() == 1;
    }
}
