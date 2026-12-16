package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.model.Slot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    List<Slot> findByMentor_User_UserIdAndEndsAtAfterOrderByStartsAt(Long userId, Instant now);

    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId AND s.mentor.user.userId <> :userId "
            + "AND s.startsAt > :now "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.bookedCount < s.capacity "
            + "AND NOT EXISTS (SELECT b FROM Booking b WHERE b.slot = s AND b.student.user.userId = :userId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED) ORDER BY s.startsAt")
    List<Slot> findBookable(@Param("mentorId") Long mentorId, @Param("userId") Long userId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.slotId = :slotId")
    Optional<Slot> findByIdForUpdate(@Param("slotId") Long slotId);

    @Modifying
    @Query("UPDATE Slot s SET s.bookedCount = s.bookedCount + 1 WHERE s.slotId = :slotId AND s.startsAt > :now "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.bookedCount < s.capacity")
    int takeSeat(@Param("slotId") Long slotId, @Param("now") Instant now);

    @Modifying
    @Query("UPDATE Slot s SET s.bookedCount = s.bookedCount - 1 WHERE s.slotId = :slotId")
    void releaseSeat(@Param("slotId") Long slotId);
}
