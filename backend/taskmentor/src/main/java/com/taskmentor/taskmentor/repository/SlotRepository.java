package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.SlotStatus;
import com.taskmentor.taskmentor.model.AvailabilityRule;
import com.taskmentor.taskmentor.model.Slot;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SlotRepository extends JpaRepository<Slot, Long> {

    String COURSES = "listedCourses";
    String COURSE_SUBJECTS = "listedCourses.subject";
    String RULE = "rule";

    String NO_CLASH = "NOT EXISTS (SELECT b FROM Booking b WHERE b.student.user.userId = :userId "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED "
            + "AND b.slot.startsAt < s.endsAt AND b.slot.endsAt > s.startsAt) "
            + "AND NOT EXISTS (SELECT t FROM Slot t WHERE t.mentor.user.userId = :userId "
            + "AND t.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN "
            + "AND t.startsAt < s.endsAt AND t.endsAt > s.startsAt)";

    String RUNNING = "s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN "
            + "AND (s.coursesOnly = false OR EXISTS (SELECT c FROM s.listedCourses c "
            + "WHERE c.status = com.taskmentor.taskmentor.enums.CourseStatus.APPROVED))";

    String BOOKABLE = RUNNING + " AND s.dropIn = false AND s.startsAt > :now AND s.bookedCount < s.capacity AND "
            + NO_CLASH;

    String JOINABLE = RUNNING + " AND s.dropIn = true AND s.endsAt > :now AND " + NO_CLASH;

    String COVERS_CHOICE = "(:subjectId IS NULL OR s.coursesOnly = false OR EXISTS (SELECT c FROM s.listedCourses c "
            + "WHERE " + MentorCourseRepository.IS_CHOICE + "))";

    interface SlotTime {
        Long getSlotId();

        Instant getStartsAt();

        SlotStatus getStatus();
    }

    @EntityGraph(attributePaths = {COURSES, COURSE_SUBJECTS, RULE})
    @Query("SELECT s FROM Slot s WHERE s.mentor.user.userId = :userId "
            + "AND (s.endsAt > :now OR (s.dropIn = true AND s.endsAt > :checkInClosing)) ORDER BY s.startsAt")
    List<Slot> findForMentor(@Param("userId") Long userId, @Param("now") Instant now,
                             @Param("checkInClosing") Instant checkInClosing);

    @EntityGraph(attributePaths = {COURSES, COURSE_SUBJECTS})
    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId AND s.mentor.user.userId <> :userId "
            + "AND " + BOOKABLE + " ORDER BY s.startsAt")
    List<Slot> findBookable(@Param("mentorId") Long mentorId, @Param("userId") Long userId, @Param("now") Instant now);

    @Query("SELECT s.slotId FROM Slot s WHERE s.mentor.mentorId = :mentorId AND " + JOINABLE + " ORDER BY s.startsAt")
    List<Long> findNextDropIns(@Param("mentorId") Long mentorId, @Param("userId") Long userId,
                               @Param("now") Instant now, Limit limit);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Slot s WHERE s.slotId IN :slotIds ORDER BY s.slotId")
    List<Slot> findAllByIdForUpdate(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.startsAt < :to AND s.endsAt > :from")
    List<Slot> findOpenForMentorBetween(@Param("mentorId") Long mentorId, @Param("from") Instant from,
                                        @Param("to") Instant to);

    @Modifying
    @Query("UPDATE Slot s SET s.rule = :rule WHERE s.slotId IN :slotIds")
    void moveToRule(@Param("slotIds") Collection<Long> slotIds, @Param("rule") AvailabilityRule rule);

    @Query("SELECT s.slotId AS slotId, s.startsAt AS startsAt, s.status AS status FROM Slot s "
            + "WHERE s.mentor.mentorId = :mentorId "
            + "AND s.rule.ruleId = (SELECT chosen.rule.ruleId FROM Slot chosen WHERE chosen.slotId = :slotId)")
    List<SlotTime> findSeries(@Param("slotId") Long slotId, @Param("mentorId") Long mentorId);

    @Query("SELECT s FROM Slot s WHERE s.mentor.user.userId = :userId "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN "
            + "AND s.startsAt < :endsAt AND s.endsAt > :startsAt ORDER BY s.startsAt LIMIT 1")
    Optional<Slot> findTaughtOverlap(@Param("userId") Long userId, @Param("startsAt") Instant startsAt,
                                     @Param("endsAt") Instant endsAt);

    @Query("SELECT s FROM Slot s WHERE s.mentor.user.userId = :userId "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.endsAt <= :now "
            + "AND ((s.endsAt >= :since AND (s.dropIn = TRUE OR EXISTS (SELECT b FROM Booking b WHERE b.slot = s "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED "
            + "AND b.task.category = com.taskmentor.taskmentor.enums.Category.TUTORING))) "
            + "OR EXISTS (SELECT a FROM Attendance a WHERE a.slot = s AND (a.decidedAt >= :since "
            + "OR a.status IN (com.taskmentor.taskmentor.enums.AttendanceStatus.WAITING, "
            + "com.taskmentor.taskmentor.enums.AttendanceStatus.DISPUTED))) "
            + "OR EXISTS (SELECT h FROM HourLog h WHERE h.slot = s AND (h.decidedAt >= :since "
            + "OR (h.status = com.taskmentor.taskmentor.enums.HourLogStatus.LOGGED "
            + "AND NOT EXISTS (SELECT a2 FROM Attendance a2 WHERE a2.slot = s))))) ORDER BY s.startsAt DESC")
    List<Slot> findLoggable(@Param("userId") Long userId, @Param("now") Instant now, @Param("since") Instant since);

    @Query("SELECT DISTINCT s FROM Slot s LEFT JOIN FETCH s.listedCourses c LEFT JOIN FETCH c.subject "
            + "WHERE s.slotId IN :slotIds ORDER BY s.startsAt")
    List<Slot> findWithCourses(@Param("slotIds") Collection<Long> slotIds);

    @Query("SELECT s.slotId FROM Slot s WHERE s.checkInCode = :code")
    Optional<Long> findIdByCheckInCode(@Param("code") String code);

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

    @Query("SELECT s FROM Slot s WHERE s.mentor.mentorId = :mentorId AND s.startsAt > :now "
            + "AND s.status = com.taskmentor.taskmentor.enums.SlotStatus.OPEN AND s.coursesOnly = true "
            + "AND EXISTS (SELECT 1 FROM Slot l JOIN l.listedCourses c WHERE l = s AND c.courseId = :courseId) "
            + "AND NOT EXISTS (SELECT 1 FROM Slot a JOIN a.listedCourses c WHERE a = s "
            + "AND c.status = com.taskmentor.taskmentor.enums.CourseStatus.APPROVED)")
    List<Slot> findPausedListing(@Param("mentorId") Long mentorId, @Param("courseId") Long courseId,
                                 @Param("now") Instant now);
}
