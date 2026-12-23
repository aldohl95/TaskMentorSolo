package com.taskmentor.taskmentor.repository;

import com.taskmentor.taskmentor.enums.CourseStatus;
import com.taskmentor.taskmentor.model.MentorCourse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MentorCourseRepository extends JpaRepository<MentorCourse, Long> {

    String ACTIVE = "c.status = com.taskmentor.taskmentor.enums.CourseStatus.APPROVED "
            + "AND c.mentor.approvalStatus = com.taskmentor.taskmentor.enums.ApprovalStatus.APPROVED";

    String IS_CHOICE = "c.subject.subjectId = :subjectId AND (:courseNumber IS NULL OR c.number = :courseNumber) "
            + "AND c.status = com.taskmentor.taskmentor.enums.CourseStatus.APPROVED";

    interface Owner {
        Long getMentorId();

        Long getSubjectId();
    }

    interface OwnCourse {
        MentorCourse getCourse();

        long getUpcomingBookings();
    }

    interface RequestedCourse {
        MentorCourse getCourse();

        long getApprovedTutors();
    }

    @Query("SELECT c.mentor.mentorId AS mentorId, c.subject.subjectId AS subjectId FROM MentorCourse c "
            + "WHERE c.courseId = :courseId")
    Optional<Owner> findOwner(@Param("courseId") Long courseId);

    Optional<MentorCourse> findByMentor_MentorIdAndSubject_SubjectIdAndNumber(Long mentorId, Long subjectId,
                                                                           String number);

    List<MentorCourse> findByMentor_MentorIdAndStatus(Long mentorId, CourseStatus status);

    List<MentorCourse> findByMentor_MentorIdAndStatusAndCourseIdIn(Long mentorId, CourseStatus status,
                                                                 Collection<Long> courseIds);

    @Query("SELECT c FROM MentorCourse c JOIN FETCH c.subject WHERE c.mentor.mentorId IN :mentorIds AND (c.status IN "
            + "(com.taskmentor.taskmentor.enums.CourseStatus.WAITING, com.taskmentor.taskmentor.enums.CourseStatus.APPROVED) "
            + "OR (c.status = com.taskmentor.taskmentor.enums.CourseStatus.DROPPED AND EXISTS (SELECT b FROM Booking b "
            + "WHERE b.task.course = c AND b.slot.startsAt > :now "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED)))")
    List<MentorCourse> findForAdmins(@Param("mentorIds") Collection<Long> mentorIds, @Param("now") Instant now);

    @Query("SELECT c FROM MentorCourse c JOIN FETCH c.subject s WHERE " + ACTIVE + " ORDER BY s.name")
    List<MentorCourse> findActive();

    @Query("SELECT c AS course, (SELECT COUNT(b) FROM Booking b WHERE b.task.course = c "
            + "AND b.status = com.taskmentor.taskmentor.enums.BookingStatus.BOOKED AND b.slot.startsAt > :now) AS upcomingBookings "
            + "FROM MentorCourse c JOIN FETCH c.subject WHERE c.mentor.user.userId = :userId "
            + "AND c.status <> com.taskmentor.taskmentor.enums.CourseStatus.DROPPED")
    List<OwnCourse> findOwnWithUpcomingBookings(@Param("userId") Long userId, @Param("now") Instant now);

    @Query("SELECT w AS course, (SELECT COUNT(c) FROM MentorCourse c WHERE c.subject = w.subject "
            + "AND c.number = w.number AND " + ACTIVE + ") AS approvedTutors "
            + "FROM MentorCourse w JOIN FETCH w.subject JOIN FETCH w.mentor m JOIN FETCH m.user "
            + "WHERE w.status = com.taskmentor.taskmentor.enums.CourseStatus.WAITING "
            + "AND m.approvalStatus = com.taskmentor.taskmentor.enums.ApprovalStatus.APPROVED "
            + "ORDER BY w.requestedAt, w.courseId")
    List<RequestedCourse> findRequestsWithApprovedTutors();
}
