package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.model.Slot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    String COURSES = "listedCourses";
    String COURSE_SUBJECTS = "listedCourses.subject";

    interface SlotTime {
        Long getSlotId();

        Instant getStartsAt();

        SlotStatus getStatus();
    }

    @EntityGraph(attributePaths = {COURSES, COURSE_SUBJECTS})
    List<Slot> findByMentor_User_UserIdAndEndsAtAfterOrderByStartsAt(Long userId, Instant now);

    @EntityGraph(attributePaths = {COURSES, COURSE_SUBJECTS})
    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId AND s.mentor.user.userId <> :userId "
            + "AND s.startsAt > :now "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.bookedCount < s.capacity "
            + "AND NOT EXISTS (SELECT b FROM Booking b WHERE b.slot = s AND b.student.user.userId = :userId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED) ORDER BY s.startsAt")
    List<Slot> findBookable(@Param("mentorId") Long mentorId, @Param("userId") Long userId, @Param("now") Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.slotId IN :slotIds ORDER BY s.slotId")
    List<Slot> findAllByIdForUpdate(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT s.slotId AS slotId, s.startsAt AS startsAt, s.status AS status FROM Slot s "
            + "WHERE s.mentor.mentorId = :mentorId "
            + "AND s.rule.ruleId = (SELECT chosen.rule.ruleId FROM Slot chosen WHERE chosen.slotId = :slotId)")
    List<SlotTime> findSeries(@Param("slotId") Long slotId, @Param("mentorId") Long mentorId);

    @Query("SELECT s FROM Slot s WHERE s.mentor.user.userId = :userId "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN "
            + "AND s.startsAt < :endsAt AND s.endsAt > :startsAt ORDER BY s.startsAt LIMIT 1")
    Optional<Slot> findTaughtOverlap(@Param("userId") Long userId, @Param("startsAt") Instant startsAt,
                                     @Param("endsAt") Instant endsAt);

    @Query("SELECT s.capacity FROM Slot s WHERE s.slotId = :slotId")
    int findCapacity(@Param("slotId") Long slotId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.startsAt > :after AND EXISTS (SELECT b FROM Booking b WHERE b.slot = s "
            + "AND b.task.taskId = :taskId AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED) "
            + "ORDER BY s.slotId")
    List<Slot> findBookedForTaskForUpdate(@Param("taskId") Long taskId, @Param("after") Instant after);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId AND s.startsAt > :now "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN ORDER BY s.slotId")
    List<Slot> findOpenNotStartedForUpdate(@Param("mentorId") Long mentorId, @Param("now") Instant now);
}
