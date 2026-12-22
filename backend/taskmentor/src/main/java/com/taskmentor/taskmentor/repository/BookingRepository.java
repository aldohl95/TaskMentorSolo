package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.BookingStatus;
import com.taskmentor.taskmentor.model.Booking;
import com.taskmentor.taskmentor.model.MentorCourse;
import com.taskmentor.taskmentor.model.Slot;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends Repository<Booking, Long> {

    String WITH_DETAILS = "SELECT b FROM Booking b JOIN FETCH b.student st JOIN FETCH st.user "
            + "JOIN FETCH b.slot s JOIN FETCH s.mentor m JOIN FETCH m.user LEFT JOIN FETCH b.task t "
            + "LEFT JOIN FETCH t.course c LEFT JOIN FETCH c.subject ";

    interface BookedCourse {
        Long getBookingId();

        Instant getStartsAt();

        Long getCourseId();
    }

    interface BookedCourseName {
        Long getSlotId();

        Long getStudentId();

        String getSubject();

        String getNumber();

        default String getName() {
            return MentorCourse.nameOf(getSubject(), getNumber());
        }
    }

    @Query("SELECT b.slot.slotId AS slotId, b.student.studentId AS studentId, sub.name AS subject, c.number AS number "
            + "FROM Booking b JOIN b.task t JOIN t.course c JOIN c.subject sub WHERE b.slot.slotId IN :slotIds "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
    List<BookedCourseName> findBookedCourseNames(@Param("slotIds") Collection<Long> slotIds);

    boolean existsBySlot_Mentor_User_UserIdAndStudent_StudentIdAndStatus(Long mentorUserId, Long studentId,
                                                                        BookingStatus status);

    boolean existsByStudent_StudentIdAndSlot_SlotIdAndStatus(Long studentId, Long slotId, BookingStatus status);

    boolean existsByBookingIdAndStatus(Long bookingId, BookingStatus status);

    @Query(WITH_DETAILS + "WHERE s.slotId IN :slotIds "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED ORDER BY b.bookingId")
    List<Booking> findActiveForSlots(@Param("slotIds") Collection<Long> slotIds);

    @Query(WITH_DETAILS + "WHERE b.bookingId = :bookingId")
    Optional<Booking> findWithDetails(@Param("bookingId") Long bookingId);

    @Query(WITH_DETAILS + "WHERE st.user.userId = :userId ORDER BY s.startsAt, b.bookingId")
    List<Booking> findForStudent(@Param("userId") Long userId);

    @Query(WITH_DETAILS + "WHERE m.user.userId = :userId ORDER BY s.startsAt, b.bookingId")
    List<Booking> findForMentor(@Param("userId") Long userId);

    @Query("SELECT b.bookingId FROM Booking b WHERE b.slot.slotId IN :slotIds "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
    List<Long> findBookedIds(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT b.bookingId FROM Booking b WHERE b.slot.slotId IN :slotIds AND b.task.taskId = :taskId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
    List<Long> findBookedIdsForTask(@Param("slotIds") Collection<Long> slotIds, @Param("taskId") Long taskId);

    @Query("SELECT b.bookingId AS bookingId, b.slot.startsAt AS startsAt, c.courseId AS courseId FROM Booking b "
            + "LEFT JOIN b.task t LEFT JOIN t.course c WHERE b.slot.slotId IN :slotIds "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED ORDER BY b.slot.startsAt, b.bookingId")
    List<BookedCourse> findBookedCourses(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT b.slot FROM Booking b WHERE b.student.user.userId = :userId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED AND b.slot.endsAt > :now")
    List<Slot> findBookedSlotsOf(@Param("userId") Long userId, @Param("now") Instant now);

    @Query("SELECT COUNT(b) FROM Booking b WHERE b.task.taskId = :taskId AND b.slot.startsAt > :now "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED")
    long countUpcomingForTask(@Param("taskId") Long taskId, @Param("now") Instant now);

    @Query(WITH_DETAILS + "WHERE b.bookingId IN :bookingIds ORDER BY s.startsAt, b.bookingId")
    List<Booking> findAllWithDetails(@Param("bookingIds") Collection<Long> bookingIds);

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
}
