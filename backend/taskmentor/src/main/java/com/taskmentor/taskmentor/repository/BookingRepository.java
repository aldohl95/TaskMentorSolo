package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    String WITH_DETAILS = "SELECT b FROM Booking b JOIN FETCH b.student st JOIN FETCH st.user "
            + "JOIN FETCH b.slot s JOIN FETCH s.mentor m JOIN FETCH m.user LEFT JOIN FETCH b.task ";

    boolean existsBySlot_Mentor_User_UserIdAndStudent_StudentId(Long mentorUserId, Long studentId);

    boolean existsByStudent_StudentIdAndSlot_SlotIdAndStatus(Long studentId, Long slotId, BookingStatus status);

    boolean existsByBookingIdAndStatus(Long bookingId, BookingStatus status);

    @Query(WITH_DETAILS + "WHERE b.bookingId = :bookingId")
    Optional<Booking> findWithDetails(@Param("bookingId") Long bookingId);

    @Query(WITH_DETAILS + "WHERE st.user.userId = :userId ORDER BY s.startsAt, b.bookingId")
    List<Booking> findForStudent(@Param("userId") Long userId);

    @Query(WITH_DETAILS + "WHERE m.user.userId = :userId ORDER BY s.startsAt, b.bookingId")
    List<Booking> findForMentor(@Param("userId") Long userId);

    @Query("SELECT b.slot.slotId FROM Booking b WHERE b.bookingId = :bookingId AND b.student.user.userId = :userId")
    Optional<Long> findSlotIdForStudent(@Param("bookingId") Long bookingId, @Param("userId") Long userId);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.student.studentId = :studentId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED AND b.slot.endsAt > :now")
    long countUpcoming(@Param("studentId") Long studentId, @Param("now") Instant now);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.student.studentId = :studentId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED "
            + "AND b.slot.startsAt < :endsAt AND b.slot.endsAt > :startsAt")
    boolean overlapsExisting(@Param("studentId") Long studentId,
                             @Param("startsAt") Instant startsAt,
                             @Param("endsAt") Instant endsAt);

    @Modifying
    @Query("UPDATE Booking b SET b.status = com.taskmentor.taskmentor.enums.BookingStatus.CANCELLED, "
            + "b.cancelledAt = :now WHERE b.bookingId = :bookingId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
    int markCancelled(@Param("bookingId") Long bookingId, @Param("now") Instant now);
}
